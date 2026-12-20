package com.sentiexception.file.service;

import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.file.domain.model.DefaultAvatar;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class AvatarUrlService {
    private static final Duration TTL = Duration.ofHours(2);
    private final DefaultAvatarService defaults;
    private final BusinessFileService files;

    // Only accept the current avatar from the authenticated account's database projection.
    public String forProfile(long avatarUploadId) {
        try {
            var file = avatarUploadId == DefaultAvatar.ID
                    ? defaults.forProfile() : files.findAttached(avatarUploadId);
            return files.signDownload(file, true, TTL).downloadUrl();
        } catch (BizException failure) {
            if (failure.getBizCode() != BizCode.FILE_STORAGE_UNAVAILABLE
                    && failure.getBizCode() != BizCode.FILE_NOT_FOUND) throw failure;
            log.warn("Avatar unavailable for upload {} ({})", avatarUploadId, failure.getBizCode());
            return null;
        }
    }
}
