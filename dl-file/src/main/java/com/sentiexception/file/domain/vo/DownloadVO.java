package com.sentiexception.file.domain.vo;

import java.time.Instant;

public record DownloadVO(String filename, String mimeType, long fileSize, String downloadUrl, Instant expiresAt) {}
