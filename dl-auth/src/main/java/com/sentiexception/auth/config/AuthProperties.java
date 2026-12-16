package com.sentiexception.auth.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("dl.auth")
public record AuthProperties(@DefaultValue("deep-learning") String issuer,
                             @DefaultValue("deep-learning-web") String audience,
                             String jwtSecret,
                             @DefaultValue("15m") Duration accessTokenTtl,
                             @DefaultValue("7d") Duration sessionTtl,
                             @DefaultValue("15m") Duration loginWindow,
                             @DefaultValue("5") int accountAttempts,
                             @DefaultValue("60") int ipAttempts) {
    public AuthProperties {
        if (issuer.isBlank() || audience.isBlank() || accessTokenTtl.toSeconds() < 1
                || sessionTtl.compareTo(accessTokenTtl) < 0 || loginWindow.toSeconds() < 1
                || accountAttempts < 1 || ipAttempts < 1) {
            throw new IllegalArgumentException("Invalid authentication configuration");
        }
    }

    @Override
    public String toString() {
        return "AuthProperties[issuer=" + issuer + ", audience=" + audience + "]";
    }
}
