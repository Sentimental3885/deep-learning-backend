package com.sentiexception.file.domain.dto;

public record StartUploadDTO(String originalFilename, String sha256, long fileSize, String mimeType) {
}
