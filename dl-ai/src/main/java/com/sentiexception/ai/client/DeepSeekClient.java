package com.sentiexception.ai.client;

import com.sentiexception.ai.config.DeepSeekProperties;
import com.sentiexception.ai.domain.model.DeepSeekMessage;
import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import jakarta.annotation.PreDestroy;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Component
@EnableConfigurationProperties(DeepSeekProperties.class)
public class DeepSeekClient {
    private static final Logger LOG = LoggerFactory.getLogger(DeepSeekClient.class);

    private final DeepSeekProperties properties;
    private final ObjectMapper json;
    private final HttpClient http;
    private final URI endpoint;

    DeepSeekClient(DeepSeekProperties properties, ObjectMapper json) {
        this.properties = properties;
        this.json = json;
        this.http = HttpClient.newBuilder().connectTimeout(properties.connectTimeout()).build();
        String base = properties.baseUrl().toString();
        this.endpoint = URI.create((base.endsWith("/") ? base : base + "/") + "chat/completions");
    }

    public boolean configured() {
        return !properties.apiKey().isBlank();
    }

    public String complete(List<DeepSeekMessage> messages) {
        if (!configured()) {
            throw new BizException(BizCode.AI_NOT_CONFIGURED);
        }
        var request = HttpRequest.newBuilder(endpoint)
                .header("Authorization", "Bearer " + properties.apiKey().strip())
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .timeout(properties.requestTimeout())
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(Map.of(
                        "model", properties.model(), "messages", messages, "stream", false,
                        "thinking", Map.of("type", "disabled"), "max_tokens", properties.maxOutputTokens()))))
                .build();

        var pending = http.sendAsync(request, HttpResponse.BodyHandlers.ofString());
        try {
            var response = pending.get(properties.requestTimeout().toMillis(), TimeUnit.MILLISECONDS);
            if (response.statusCode() == 429) {
                throw new BizException(BizCode.AI_UPSTREAM_RATE_LIMITED);
            }
            if (response.statusCode() != 200) {
                LOG.warn("DeepSeek 调用返回 HTTP {}", response.statusCode());
                throw new BizException(BizCode.AI_UPSTREAM_ERROR);
            }
            JsonNode content = json.readTree(response.body()).path("choices").path(0).path("message").path("content");
            if (!content.isString() || content.asString().isBlank()) {
                throw new BizException(BizCode.AI_UPSTREAM_ERROR);
            }
            return content.asString();
        } catch (TimeoutException exception) {
            pending.cancel(true);
            throw new BizException(BizCode.AI_UPSTREAM_TIMEOUT);
        } catch (InterruptedException exception) {
            pending.cancel(true);
            Thread.currentThread().interrupt();
            throw new BizException(BizCode.AI_UPSTREAM_ERROR);
        } catch (ExecutionException exception) {
            throw new BizException(exception.getCause() instanceof HttpTimeoutException
                    ? BizCode.AI_UPSTREAM_TIMEOUT : BizCode.AI_UPSTREAM_ERROR);
        } catch (JacksonException exception) {
            throw new BizException(BizCode.AI_UPSTREAM_ERROR);
        }
    }

    @PreDestroy
    public void close() {
        http.shutdownNow();
    }
}
