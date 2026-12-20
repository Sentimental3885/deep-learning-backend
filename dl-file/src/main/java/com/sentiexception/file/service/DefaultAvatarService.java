package com.sentiexception.file.service;

import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.file.domain.model.DefaultAvatar;
import com.sentiexception.file.domain.query.StoredFile;
import com.sentiexception.file.domain.vo.DownloadVO;
import com.sentiexception.infrastructure.s3.AmazonS3Client;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.exception.SdkException;

@Service
@RequiredArgsConstructor
public class DefaultAvatarService {
    private final AmazonS3Client storage;
    private final BusinessFileService files;
    private StoredFile avatar;
    private Instant retryAfter = Instant.MIN;

    public DownloadVO download(boolean preview) {
        return files.signDownload(ensureUploaded(), preview);
    }

    // Each deployment shares the same immutable object, outside user upload cleanup.
    // Don't queue a new S3 upload for every login during an outage. Explicit downloads can retry.
    synchronized StoredFile forProfile() {
        if (avatar == null && Instant.now().isBefore(retryAfter)) {
            throw new BizException(BizCode.FILE_STORAGE_UNAVAILABLE);
        }
        return ensureUploaded();
    }

    private synchronized StoredFile ensureUploaded() {
        if (avatar != null) return avatar;
        try {
            byte[] bytes = new ClassPathResource("avatars/default.jpg").getContentAsByteArray();
            String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
            String key = "system/avatars/default-" + hash + ".jpg";
            storage.uploadIfAbsent(key, bytes, "image/jpeg");
            avatar = new StoredFile(DefaultAvatar.ID, "default.jpg", "image/jpeg", bytes.length, key);
            return avatar;
        } catch (IOException | SdkException | NoSuchAlgorithmException failure) {
            retryAfter = Instant.now().plusSeconds(30);
            throw new BizException(BizCode.FILE_STORAGE_UNAVAILABLE, failure);
        }
    }
}
