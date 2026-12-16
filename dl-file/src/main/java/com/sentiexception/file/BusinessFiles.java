package com.sentiexception.file;

import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.infrastructure.s3.AmazonS3Client;
import org.springframework.http.ContentDisposition;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import software.amazon.awssdk.core.exception.SdkException;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

@Service
public class BusinessFiles {
    private static final Set<String> PREVIEWABLE = Set.of("application/pdf", "image/png", "image/jpeg",
            "image/gif", "image/webp", "image/avif", "image/bmp");
    private static final String FILE_DETAILS = """
            SELECT u.id AS uploadId, u.original_filename AS filename, a.mime_type AS mimeType,
                   a.file_size AS fileSize, a.object_key AS objectKey
            FROM file_upload u JOIN file_asset a ON a.id = u.asset_id
            WHERE u.id = :id AND u.delete_time IS NULL AND a.status = 0
            """;
    private final JdbcClient db;
    private final AmazonS3Client storage;

    BusinessFiles(JdbcClient db, AmazonS3Client storage) {
        this.db = db;
        this.storage = storage;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void bind(long userId, List<Long> ids, Set<Long> alreadyAttached, Consumer<Attachment> validate) {
        if (ids.size() > 20 || ids.stream().anyMatch(id -> id == null || id <= 0)
                || new HashSet<>(ids).size() != ids.size()) {
            throw new BizException(BizCode.FILE_UPLOAD_INVALID_REQUEST);
        }
        for (long id : ids.stream().sorted().toList()) {
            if (alreadyAttached.contains(id)) {
                continue;
            }
            int updated = db.sql("""
                    UPDATE file_upload SET status = 1 WHERE id = :id AND user_id = :user
                    AND status = 0 AND delete_time IS NULL
                    """).param("id", id).param("user", userId).update();
            if (updated != 1) {
                throw new BizException(BizCode.FILE_NOT_FOUND);
            }
            validate.accept(attachment(id));
        }
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void release(long uploadId) {
        db.sql("UPDATE file_upload SET status = 0 WHERE id = :id AND status = 1")
                .param("id", uploadId).update();
    }

    public Attachment attachment(long id) {
        return findAttached(id).attachment();
    }

    public Download download(long id, boolean preview) {
        StoredFile file = findAttached(id);
        boolean inline = preview && PREVIEWABLE.contains(file.mimeType());
        String disposition = (inline ? ContentDisposition.inline() : ContentDisposition.attachment())
                .filename(file.filename(), StandardCharsets.UTF_8)
                .build().toString();
        try {
            var signed = storage.presignDownload(file.objectKey(), disposition,
                    inline ? file.mimeType() : "application/octet-stream", Duration.ofMinutes(5));
            return new Download(file.filename(), file.mimeType(), file.fileSize(), signed.url(), signed.expiresAt());
        } catch (SdkException | IllegalArgumentException failure) {
            throw new BizException(BizCode.FILE_STORAGE_UNAVAILABLE, failure);
        }
    }

    public void deleteDraft(long userId, long id) {
        if (db.sql("""
                UPDATE file_upload SET status = 2, delete_time = CURRENT_TIMESTAMP
                WHERE id = :id AND user_id = :user AND status = 0 AND delete_time IS NULL
                """).param("id", id).param("user", userId).update() == 1) {
            return;
        }
        int status = db.sql("SELECT status FROM file_upload WHERE id = :id AND user_id = :user")
                .param("id", id).param("user", userId).query(Integer.class).optional()
                .orElseThrow(() -> new BizException(BizCode.FILE_NOT_FOUND));
        if (status == 1) {
            throw new BizException(BizCode.FILE_ALREADY_CONFIRMED);
        }
    }

    private StoredFile findAttached(long id) {
        return db.sql(FILE_DETAILS + " AND u.status = 1").param("id", id).query(StoredFile.class)
                .optional().orElseThrow(() -> new BizException(BizCode.FILE_NOT_FOUND));
    }

    private record StoredFile(long uploadId, String filename, String mimeType, long fileSize, String objectKey) {
        Attachment attachment() {
            return new Attachment(uploadId, filename, mimeType, fileSize);
        }
    }
    public record Attachment(long uploadId, String filename, String mimeType, long fileSize) {}
    public record Download(String filename, String mimeType, long fileSize, String downloadUrl, Instant expiresAt) {}
}
