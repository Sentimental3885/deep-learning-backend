package com.sentiexception.file.domain.model;

public record UploadSession(long userId, String originalFilename, String expectedSha256, long expectedSize,
                            String expectedMimeType, String tempObjectKey) {
}
