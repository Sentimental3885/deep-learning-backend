package com.sentiexception.ai.config;

import java.net.URI;
import java.time.Duration;
import java.util.Locale;
import java.util.Set;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("dl.ai.deepseek")
public record DeepSeekProperties(
        @DefaultValue("") String apiKey,
        @DefaultValue("deepseek-flash") String model,
        @DefaultValue("https://api.deepseek.com") URI baseUrl,
        @DefaultValue("5s") Duration connectTimeout,
        @DefaultValue("60s") Duration requestTimeout,
        @DefaultValue("2048") int maxOutputTokens,
        @DefaultValue("12") int contextTurns
) {
    public DeepSeekProperties {
        String host = baseUrl.getHost();
        boolean localHttp = "http".equalsIgnoreCase(baseUrl.getScheme()) && host != null
                && Set.of("localhost", "127.0.0.1", "[::1]").contains(host.toLowerCase(Locale.ROOT));
        if (host == null || (!"https".equalsIgnoreCase(baseUrl.getScheme()) && !localHttp)
                || baseUrl.getUserInfo() != null || baseUrl.getQuery() != null || baseUrl.getFragment() != null) {
            throw new IllegalArgumentException("DeepSeek 基础地址须为 HTTPS，本机测试可使用 HTTP");
        }
        if (model.isBlank() || model.length() > 128 || connectTimeout.toMillis() < 1
                || requestTimeout.compareTo(connectTimeout) < 0 || requestTimeout.compareTo(Duration.ofMinutes(10)) > 0
                || maxOutputTokens < 1 || maxOutputTokens > 393216 || contextTurns < 0 || contextTurns > 50) {
            throw new IllegalArgumentException("DeepSeek 模型、超时、输出上限或上下文轮数无效");
        }
    }

    @Override
    public String toString() {
        return "DeepSeekProperties[model=" + model + "]";
    }
}
