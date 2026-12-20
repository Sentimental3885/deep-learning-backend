package com.sentiexception.auth.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("dl.email-code")
public record EmailCodeProperties(@DefaultValue("") String secret,
                                  @DefaultValue("300") int ttlSeconds,
                                  @DefaultValue("60") int cooldownSeconds,
                                  @DefaultValue("5") int attempts,
                                  @DefaultValue("10") int emailHourlyLimit,
                                  @DefaultValue("30") int ipHourlyLimit) {
    public EmailCodeProperties {
        if ((!secret.isBlank() && secret.length() < 32) || ttlSeconds < 1 || cooldownSeconds < 1
                || cooldownSeconds > ttlSeconds || attempts < 1 || emailHourlyLimit < 1 || ipHourlyLimit < 1) {
            throw new IllegalArgumentException("Invalid email verification settings");
        }
    }

    @Override
    public String toString() {
        return "EmailCodeProperties[ttlSeconds=" + ttlSeconds + "]";
    }
}
