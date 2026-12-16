package com.sentiexception.file.service;

import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.file.component.FileUploadSessions;
import com.sentiexception.file.config.FileUploadProperties;
import com.sentiexception.file.domain.dto.UploadRequestDTO;
import com.sentiexception.file.domain.enums.UploadTransition;
import com.sentiexception.file.domain.model.UploadSession;
import com.sentiexception.file.domain.po.NewUploadPO;
import com.sentiexception.file.domain.query.CompletedUploadRow;
import com.sentiexception.file.domain.query.FileAssetRow;
import com.sentiexception.file.domain.vo.StartUploadVO;
import com.sentiexception.file.mapper.FileUploadMapper;
import com.sentiexception.infrastructure.s3.AmazonS3Client;
import com.sentiexception.infrastructure.s3.AmazonS3Client.PresignedUpload;
import com.sentiexception.infrastructure.s3.AmazonS3Client.UploadedObject;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;
import software.amazon.awssdk.services.s3.model.S3Exception;

@Slf4j
@Service
@Transactional(propagation = Propagation.NOT_SUPPORTED)
public class FileUploadService {

    private static final long MAX_SINGLE_COPY_BYTES = 5L * 1024 * 1024 * 1024;
    private static final Pattern SHA256 = Pattern.compile("[0-9a-fA-F]{64}");
    private static final Pattern MIME_TYPE = Pattern.compile("[a-z0-9!#$&^_.+-]+/[a-z0-9!#$&^_.+-]+");

    private final FileUploadMapper files;
    private final FileUploadSessions sessions;
    private final FileUploadProperties properties;
    private final AmazonS3Client storage;
    private final TransactionTemplate transaction;

    FileUploadService(FileUploadMapper files, FileUploadSessions sessions, FileUploadProperties properties,
                      AmazonS3Client storage, PlatformTransactionManager transactionManager) {
        this.files = files;
        this.sessions = sessions;
        this.properties = properties;
        this.storage = storage;
        // 对象清理和会话更新必须发生在这笔数据库事务提交之后。
        this.transaction = new TransactionTemplate(transactionManager);
        this.transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.transaction.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
    }

    /** 业务传入当前用户及已通过业务规则校验的文件声明。 */
    public StartUploadVO initUpload(UploadRequestDTO request) {
        if (request == null) {
            throw new BizException(BizCode.FILE_UPLOAD_INVALID_REQUEST);
        }
        validateUser(request.userId());
        String mimeType = request.mimeType() == null ? "" : request.mimeType().strip().toLowerCase(Locale.ROOT);
        validateFile(request, mimeType);
        String sha256 = request.sha256().toLowerCase(Locale.ROOT);

        Long instantUploadId = transaction.execute(status -> {
            Long assetId = files.findReusableAssetId(sha256, request.fileSize(), request.userId());
            if (assetId == null) {
                return null;
            }
            return insertDraft(request.userId(), assetId, request.originalFilename(), null);
        });
        if (instantUploadId != null) {
            return new StartUploadVO(false, instantUploadId, null, null, null, null);
        }

        String sessionId = UUID.randomUUID().toString();
        String objectKey = tempKey(sessionId);
        PresignedUpload upload = storage.presignUpload(objectKey, request.fileSize(), mimeType, sha256,
                properties.urlTtl());
        sessions.create(sessionId, new UploadSession(request.userId(), request.originalFilename(), sha256,
                request.fileSize(), mimeType, objectKey));
        return new StartUploadVO(true, null, sessionId, upload.url(), upload.headers(), upload.expiresAt());
    }

    /** 确认已直传的临时对象，返回当前用户的文件上传记录 ID。 */
    public long completeUpload(long userId, String sessionId) {
        validateUser(userId);
        String id = normalizeSessionId(sessionId);
        CompletedUploadRow completed = files.findCompletedUpload(id, userId);
        if (completed != null) {
            return recoverCompletion(userId, id, completed);
        }

        UploadSession session = sessions.find(id, userId);
        if (session == null) {
            // 并发请求可能刚提交数据，且其会话已过期。
            return recoverCompletion(userId, id, files.findCompletedUpload(id, userId));
        }

        String token = UUID.randomUUID().toString();
        UploadTransition transition = sessions.acquireConfirmation(id, userId, token);
        if (transition != UploadTransition.ACCEPTED) {
            completed = files.findCompletedUpload(id, userId);
            if (completed != null) {
                return recoverCompletion(userId, id, completed);
            }
            throw new BizException(switch (transition) {
                case CONFIRMING -> BizCode.FILE_UPLOAD_CONFIRMING;
                case FAILED -> BizCode.FILE_UPLOAD_FAILED;
                default -> BizCode.FILE_UPLOAD_SESSION_INVALID;
            });
        }

        long uploadId;
        try {
            UploadedObject uploaded = verifyObject(session);
            uploadId = commitUpload(id, session, uploaded);
        } catch (S3Exception exception) {
            // 缺失或条件复制失败是终态，传输、授权和服务端故障保留重试机会。
            boolean objectInvalid = exception.statusCode() == 404 || exception.statusCode() == 412;
            endConfirmation(id, token, session.tempObjectKey(), objectInvalid);
            if (objectInvalid) {
                throw new BizException(BizCode.FILE_UPLOAD_INVALID_OBJECT);
            }
            throw exception;
        } catch (BizException exception) {
            endConfirmation(id, token, session.tempObjectKey(),
                    exception.getBizCode() == BizCode.FILE_UPLOAD_INVALID_OBJECT);
            throw exception;
        } catch (RuntimeException exception) {
            endConfirmation(id, token, session.tempObjectKey(), false);
            throw exception;
        }

        onCommitted(userId, id, uploadId, session.tempObjectKey());
        return uploadId;
    }

    /** 取消尚未进入确认流程的上传。同一会话可重复取消。 */
    public void cancelUpload(long userId, String sessionId) {
        validateUser(userId);
        String id = normalizeSessionId(sessionId);
        if (files.findCompletedUpload(id, userId) != null) {
            throw new BizException(BizCode.FILE_UPLOAD_ALREADY_COMPLETED);
        }

        switch (sessions.cancel(id, userId)) {
            case ACCEPTED, FAILED -> deleteObjectBestEffort(tempKey(id));
            case CONFIRMING -> throw new BizException(BizCode.FILE_UPLOAD_CONFIRMING);
            case SUCCESS -> throw new BizException(BizCode.FILE_UPLOAD_ALREADY_COMPLETED);
            case INVALID -> {
                if (files.findCompletedUpload(id, userId) != null) {
                    throw new BizException(BizCode.FILE_UPLOAD_ALREADY_COMPLETED);
                }
                throw new BizException(BizCode.FILE_UPLOAD_SESSION_INVALID);
            }
        }
    }

    private UploadedObject verifyObject(UploadSession session) {
        UploadedObject uploaded = storage.headUpload(session.tempObjectKey());
        String expectedChecksum = Base64.getEncoder().encodeToString(HexFormat.of().parseHex(session.expectedSha256()));
        if (!Long.valueOf(session.expectedSize()).equals(uploaded.size())
                || !session.expectedMimeType().equalsIgnoreCase(uploaded.contentType())
                || !expectedChecksum.equals(uploaded.checksumSha256())
                || uploaded.eTag() == null || uploaded.eTag().isBlank()) {
            throw new BizException(BizCode.FILE_UPLOAD_INVALID_OBJECT);
        }
        return uploaded;
    }

    private long commitUpload(String sessionId, UploadSession session, UploadedObject object) {
        try {
            return transaction.execute(status -> {
                CompletedUploadRow existing = files.findCompletedUpload(sessionId, session.userId());
                if (existing != null) {
                    return activeUploadId(existing);
                }

                FileAssetRow asset = files.findAsset(session.expectedSha256(), session.expectedSize());
                if (asset == null) {
                    String candidate = "assets/" + UUID.randomUUID();
                    files.reserveAsset(candidate, session.expectedSha256(), session.expectedSize(),
                            session.expectedMimeType());
                    asset = files.findAsset(session.expectedSha256(), session.expectedSize());
                    if (asset != null && candidate.equals(asset.objectKey())) {
                        // 唯一键锁在提交前由这笔事务持有，并发确认只能复用转正成功的资产。
                        cleanUpOnRollback(candidate);
                        storage.copyVerifiedUpload(session.tempObjectKey(), candidate, object);
                    }
                }
                if (asset == null || asset.status() != 0) {
                    throw new BizException(BizCode.FILE_ASSET_UNAVAILABLE);
                }
                return insertDraft(session.userId(), asset.id(), session.originalFilename(), sessionId);
            });
        } catch (DuplicateKeyException exception) {
            // 确认租期届满后被重试接管时，会话唯一键仍可拦住重复上传记录。
            CompletedUploadRow completed = files.findCompletedUpload(sessionId, session.userId());
            if (completed == null) {
                throw exception;
            }
            return activeUploadId(completed);
        }
    }

    private long insertDraft(long userId, long assetId, String originalFilename, String sessionId) {
        NewUploadPO upload = new NewUploadPO(userId, assetId, originalFilename, sessionId);
        files.insertDraft(upload);
        if (upload.getId() == null) {
            throw new IllegalStateException("未取得文件上传记录 ID");
        }
        return upload.getId();
    }

    private long recoverCompletion(long userId, String sessionId, CompletedUploadRow completed) {
        if (completed == null) {
            throw new BizException(BizCode.FILE_UPLOAD_SESSION_INVALID);
        }
        long uploadId = activeUploadId(completed);
        onCommitted(userId, sessionId, uploadId, tempKey(sessionId));
        return uploadId;
    }

    private static long activeUploadId(CompletedUploadRow completed) {
        if (completed.deleted()) {
            throw new BizException(BizCode.FILE_UPLOAD_DELETED);
        }
        return completed.id();
    }

    private void onCommitted(long userId, String sessionId, long uploadId, String objectKey) {
        try {
            sessions.recordSuccess(sessionId, userId, uploadId);
        } catch (RuntimeException exception) {
            log.warn("上传记录已提交，会话状态更新失败，sessionId={}", sessionId, exception);
        }
        deleteObjectBestEffort(objectKey);
    }

    private void endConfirmation(String sessionId, String token, String objectKey, boolean failed) {
        try {
            if (sessions.endConfirmation(sessionId, token, failed) && failed) {
                deleteObjectBestEffort(objectKey);
            }
        } catch (RuntimeException exception) {
            log.warn("释放文件上传会话失败，sessionId={}", sessionId, exception);
        }
    }

    private void cleanUpOnRollback(String objectKey) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_ROLLED_BACK) {
                    deleteObjectBestEffort(objectKey);
                } else if (status == STATUS_UNKNOWN) {
                    log.warn("文件资产事务结果未知，需核对正式对象，key={}", objectKey);
                }
            }
        });
    }

    private void deleteObjectBestEffort(String objectKey) {
        try {
            storage.delete(objectKey);
        } catch (RuntimeException exception) {
            log.warn("清理上传对象失败，key={}", objectKey, exception);
        }
    }

    private static void validateUser(long userId) {
        if (userId <= 0) {
            throw new BizException(BizCode.FILE_UPLOAD_INVALID_REQUEST, "上传用户 ID 无效");
        }
    }

    private static void validateFile(UploadRequestDTO request, String mimeType) {
        String filename = request.originalFilename();
        if (filename == null || filename.isBlank() || filename.codePointCount(0, filename.length()) > 255
                || filename.codePoints().anyMatch(Character::isISOControl)
                || filename.contains("/") || filename.indexOf('\\') >= 0) {
            throw new BizException(BizCode.FILE_UPLOAD_INVALID_REQUEST, "原始文件名无效");
        }
        if (request.sha256() == null || !SHA256.matcher(request.sha256()).matches()) {
            throw new BizException(BizCode.FILE_UPLOAD_INVALID_REQUEST, "SHA-256 必须为 64 位十六进制字符");
        }
        if (request.fileSize() <= 0 || request.fileSize() > MAX_SINGLE_COPY_BYTES) {
            throw new BizException(BizCode.FILE_UPLOAD_INVALID_REQUEST, "文件大小超出单次上传范围");
        }
        if (mimeType.length() > 128 || !MIME_TYPE.matcher(mimeType).matches()) {
            throw new BizException(BizCode.FILE_UPLOAD_INVALID_REQUEST, "MIME 类型无效");
        }
    }

    private static String normalizeSessionId(String sessionId) {
        if (sessionId != null && sessionId.length() == 36) {
            try {
                String normalized = UUID.fromString(sessionId).toString();
                if (normalized.equalsIgnoreCase(sessionId)) {
                    return normalized;
                }
            } catch (IllegalArgumentException ignored) {
                // 同无效或不属于当前用户的会话使用同一个错误码。
            }
        }
        throw new BizException(BizCode.FILE_UPLOAD_SESSION_INVALID);
    }

    private static String tempKey(String sessionId) {
        return "temp/" + sessionId;
    }
}
