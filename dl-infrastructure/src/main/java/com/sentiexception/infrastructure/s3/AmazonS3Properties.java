package com.sentiexception.infrastructure.s3;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("dl.amazon")
public record AmazonS3Properties(
        String endpoint,
        String accessKeyId,
        String secretAccessKey,
        String bucket,
        @DefaultValue("us-east-1") String region,
        @DefaultValue("false") boolean pathStyleAccess
) {
}
