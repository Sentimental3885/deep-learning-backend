package com.sentiexception.file.domain.dto;

public record UploadRequestDTO(long userId, String originalFilename, String sha256, long fileSize, String mimeType) {
}
