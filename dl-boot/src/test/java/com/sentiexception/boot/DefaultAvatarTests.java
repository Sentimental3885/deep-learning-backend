package com.sentiexception.boot;

import com.sentiexception.common.exception.BizException;
import com.sentiexception.file.domain.query.StoredFile;
import com.sentiexception.file.mapper.BusinessFileMapper;
import com.sentiexception.file.service.AvatarUrlService;
import com.sentiexception.infrastructure.s3.AmazonS3Properties;
import java.util.Optional;
import com.sentiexception.file.service.BusinessFileService;
import com.sentiexception.file.service.DefaultAvatarService;
import com.sentiexception.file.service.FileDownloadService;
import com.sentiexception.framework.context.LoginPrincipal;
import com.sentiexception.infrastructure.s3.AmazonS3Client;
import com.sentiexception.system.domain.query.AccountProfileRow;
import com.sentiexception.system.mapper.UserProfileMapper;
import com.sentiexception.system.strategy.AvatarDownloadAccess;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.services.s3.model.S3Exception;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DefaultAvatarTests {
    @Test
    void profileSignsBothAvatarsForTwoHoursAndLeavesDownloadsAtFiveMinutes() {
        var storage = new AmazonS3Client(new AmazonS3Properties(null, "test", "test-secret",
                "test-avatar-bucket", "ap-northeast-1", false)) {
            @Override
            public void uploadIfAbsent(String key, byte[] bytes, String contentType) {
                assertTrue(key.startsWith("system/avatars/default-"));
            }
        };
        try {
            var mapper = mock(BusinessFileMapper.class);
            when(mapper.findAttached(42L)).thenReturn(Optional.of(
                    new StoredFile(42, "me.png", "image/png", 50, "uploads/me.png")));
            var files = new BusinessFileService(mapper, storage);
            var urls = new AvatarUrlService(new DefaultAvatarService(storage, files), files);
            var defaultUrl = urls.forProfile(-1);
            assertTrue(defaultUrl.contains("/system/avatars/default-"));
            assertTrue(defaultUrl.contains("X-Amz-Expires=7200"));
            var customUrl = urls.forProfile(42);
            assertTrue(customUrl.contains("/uploads/me.png"));
            assertTrue(customUrl.contains("X-Amz-Expires=7200"));
            assertTrue(files.download(42, true).downloadUrl().contains("X-Amz-Expires=300"));
            assertNull(urls.forProfile(99));
        } finally {
            storage.destroy();
        }
    }

    @Test
    void unavailableStorageDoesNotBlockLoginOrRepeatedlyRetry() {
        var storage = mock(AmazonS3Client.class);
        var files = new BusinessFileService(mock(BusinessFileMapper.class), storage);
        var urls = new AvatarUrlService(new DefaultAvatarService(storage, files), files);
        doThrow(S3Exception.builder().statusCode(503).build())
                .when(storage).uploadIfAbsent(anyString(), any(), anyString());
        assertNull(urls.forProfile(-1));
        assertNull(urls.forProfile(-1));
        verify(storage).uploadIfAbsent(anyString(), any(), anyString());
    }

    @Test
    void defaultIsSharedButOnlyAccessibleAsCurrentAvatar() {
        var storage = mock(AmazonS3Client.class);
        var mapper = mock(BusinessFileMapper.class);
        var files = new BusinessFileService(mapper, storage);
        var profiles = mock(UserProfileMapper.class);
        when(profiles.avatar(7)).thenReturn(null);
        var service = new FileDownloadService(files, new DefaultAvatarService(storage, files),
                List.of(new AvatarDownloadAccess(profiles)));
        var actor = new LoginPrincipal(7, 1, null, "test", 1, false);
        var profile = new AccountProfileRow(null, null, null, false, null, null);
        assertEquals(-1L, profile.avatarUploadId());
        assertThrows(BizException.class, () -> service.download(actor, -1, "AVATAR", 8, true));
        verifyNoInteractions(storage);
        when(storage.presignDownload(startsWith("system/avatars/default-"), startsWith("inline"),
                eq("image/jpeg"), eq(Duration.ofMinutes(5))))
                .thenReturn(new AmazonS3Client.PresignedDownload("signed", Instant.now().plusSeconds(300)));
        doThrow(S3Exception.builder().statusCode(503).build()).doNothing()
                .when(storage).uploadIfAbsent(anyString(), any(), anyString());
        assertThrows(BizException.class, () -> service.download(actor, -1, "AVATAR", 7, true));
        assertEquals("signed", service.download(actor, -1, "AVATAR", 7, true).downloadUrl());
        assertTrue(service.download(actor, -1, "AVATAR", 7, true).fileSize() > 0);
        when(profiles.avatar(7)).thenReturn(42L);
        assertThrows(BizException.class, () -> service.download(actor, -1, "AVATAR", 7, true));
        when(profiles.avatar(7)).thenReturn(null);
        assertEquals("signed", service.download(actor, -1, "AVATAR", 7, true).downloadUrl());
        verify(storage, times(2)).uploadIfAbsent(startsWith("system/avatars/default-"), any(), eq("image/jpeg"));
        verifyNoInteractions(mapper);
    }
}
