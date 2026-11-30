package com.sentiexception.file.domain.dto;

public record UploadRequest(long userId, String originalFilename, String sha256, long fileSize, String mimeType) {
}
