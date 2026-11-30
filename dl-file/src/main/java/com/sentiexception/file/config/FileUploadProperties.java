package com.sentiexception.file.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

@ConfigurationProperties("dl.file.upload")
public record FileUploadProperties(
        @DefaultValue("15m") Duration urlTtl,
        @DefaultValue("30m") Duration sessionTtl,
        @DefaultValue("5m") Duration confirmingTimeout
) {
    public FileUploadProperties {
        if (urlTtl.toMillis() < 1 || urlTtl.compareTo(Duration.ofDays(7)) > 0
                || confirmingTimeout.toMillis() < 1
                || sessionTtl.compareTo(urlTtl) <= 0
                || sessionTtl.compareTo(confirmingTimeout) <= 0) {
            throw new IllegalArgumentException("文件上传会话有效期须大于签名和确认超时，签名有效期最长为 7 天");
        }
    }
}
