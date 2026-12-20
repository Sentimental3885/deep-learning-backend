package com.sentiexception.file.service;

import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.file.domain.query.StoredFile;
import com.sentiexception.file.domain.vo.AttachmentVO;
import com.sentiexception.file.domain.vo.DownloadVO;
import com.sentiexception.file.mapper.BusinessFileMapper;
import com.sentiexception.infrastructure.s3.AmazonS3Client;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import software.amazon.awssdk.core.exception.SdkException;

@Service
@RequiredArgsConstructor
public class BusinessFileService {
    private static final Set<String> PREVIEWABLE = Set.of("application/pdf", "image/png", "image/jpeg",
            "image/gif", "image/webp", "image/avif", "image/bmp");

    private final BusinessFileMapper mapper;
    private final AmazonS3Client storage;

    @Transactional(propagation = Propagation.MANDATORY)
    public void bind(long userId, List<Long> ids, Set<Long> alreadyAttached, Consumer<AttachmentVO> validate) {
        if (ids.size() > 20 || ids.stream().anyMatch(id -> id == null || id <= 0)
                || new HashSet<>(ids).size() != ids.size()) {
            throw new BizException(BizCode.FILE_UPLOAD_INVALID_REQUEST);
        }
        for (long id : ids.stream().sorted().toList()) {
            if (alreadyAttached.contains(id)) {
                continue;
            }
            int updated = mapper.bind(id, userId);
            if (updated != 1) {
                throw new BizException(BizCode.FILE_NOT_FOUND);
            }
            validate.accept(attachment(id));
        }
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void release(long uploadId) {
        mapper.release(uploadId);
    }

    public AttachmentVO attachment(long id) {
        return findAttached(id).attachment();
    }

    public DownloadVO download(long id, boolean preview) {
        return signDownload(findAttached(id), preview);
    }

    DownloadVO signDownload(StoredFile file, boolean preview) {
        return signDownload(file, preview, Duration.ofMinutes(5));
    }

    DownloadVO signDownload(StoredFile file, boolean preview, Duration ttl) {
        boolean inline = preview && PREVIEWABLE.contains(file.mimeType());
        String disposition = (inline ? ContentDisposition.inline() : ContentDisposition.attachment())
                .filename(file.filename(), StandardCharsets.UTF_8)
                .build().toString();
        try {
            var signed = storage.presignDownload(file.objectKey(), disposition,
                    inline ? file.mimeType() : "application/octet-stream", ttl);
            return new DownloadVO(file.filename(), file.mimeType(), file.fileSize(), signed.url(), signed.expiresAt());
        } catch (SdkException | IllegalArgumentException failure) {
            throw new BizException(BizCode.FILE_STORAGE_UNAVAILABLE, failure);
        }
    }

    public void deleteDraft(long userId, long id) {
        if (mapper.deleteDraft(id, userId) == 1) {
            return;
        }
        int status = mapper.findStatus(id, userId)
                .orElseThrow(() -> new BizException(BizCode.FILE_NOT_FOUND));
        if (status == 1) {
            throw new BizException(BizCode.FILE_ALREADY_CONFIRMED);
        }
    }

    StoredFile findAttached(long id) {
        return mapper.findAttached(id).orElseThrow(() -> new BizException(BizCode.FILE_NOT_FOUND));
    }
}
