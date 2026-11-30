package com.sentiexception.file.domain.entity;

public record UploadSession(long userId, String originalFilename, String expectedSha256, long expectedSize,
                            String expectedMimeType, String tempObjectKey) {
}
