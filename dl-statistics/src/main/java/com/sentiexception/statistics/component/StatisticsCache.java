package com.sentiexception.statistics.component;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.function.Supplier;
import java.util.concurrent.atomic.AtomicLong;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
@RequiredArgsConstructor
public class StatisticsCache {
    private static final Duration TTL = Duration.ofSeconds(60);
    private static final Duration IO_TIMEOUT = Duration.ofMillis(250);
    private final StringRedisTemplate redis;
    private final ObjectMapper json;
    private final StatisticsIo io;
    private final LinkedHashMap<String, Entry> local = new LinkedHashMap<>(16, 0.75f, true);
    private final AtomicLong redisRetryAt = new AtomicLong();
    @Value("${dl.statistics.cache-enabled:true}") private boolean enabled;

    public <T> T get(String key, Class<T> type, Supplier<T> loader) {
        if (!enabled) return loader.get();
        synchronized (local) {
            Entry entry = local.get(key);
            if (entry != null && entry.expiresAt > System.currentTimeMillis()) return type.cast(entry.value);
            local.remove(key);
        }
        String redisKey = "dl:statistics:v1:" + key;
        if (System.currentTimeMillis() >= redisRetryAt.get()) {
            Read read = io.call(() -> new Read(redis.opsForValue().get(redisKey)), IO_TIMEOUT, null);
            if (read == null) {
                redisRetryAt.set(System.currentTimeMillis() + 30_000);
            } else if (read.json != null) {
                try {
                    // The stored envelope supplies the original expiry; a local hit cannot extend Redis TTL.
                    var tree = json.readTree(read.json);
                    long expiresAt = tree.path("expiresAt").asLong();
                    if (expiresAt > System.currentTimeMillis()) {
                        T value = json.treeToValue(tree.path("value"), type);
                        put(key, value, expiresAt);
                        return value;
                    }
                } catch (RuntimeException invalidCache) {
                    // Ignore obsolete/corrupt cache values and rebuild from business data.
                }
            }
        }
        T value = loader.get();
        long expiresAt = System.currentTimeMillis() + TTL.toMillis();
        put(key, value, expiresAt);
        if (System.currentTimeMillis() >= redisRetryAt.get()) {
            Boolean written = io.call(() -> {
                redis.opsForValue().set(redisKey, json.writeValueAsString(new Entry(value, expiresAt)), TTL);
                return true;
            }, IO_TIMEOUT, false);
            if (!written) redisRetryAt.set(System.currentTimeMillis() + 30_000);
        }
        return value;
    }

    private void put(String key, Object value, long expiresAt) {
        synchronized (local) {
            local.put(key, new Entry(value, expiresAt));
            while (local.size() > 256) local.remove(local.keySet().iterator().next());
        }
    }
    private record Read(String json) {}
    private record Entry(Object value, long expiresAt) {}
}
