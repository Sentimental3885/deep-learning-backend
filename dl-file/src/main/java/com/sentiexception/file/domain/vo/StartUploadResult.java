package com.sentiexception.file.domain.vo;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public record StartUploadResult(
        boolean needUpload,
        Long uploadId,
        String sessionId,
        String uploadUrl,
        Map<String, List<String>> uploadHeaders,
        Instant expireAt
) {
}
