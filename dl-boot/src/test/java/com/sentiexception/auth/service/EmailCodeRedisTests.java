package com.sentiexception.auth.service;

import com.sentiexception.auth.config.EmailCodeProperties;
import com.sentiexception.auth.domain.model.EmailCodeTarget;
import com.sentiexception.infrastructure.redis.RedisClient;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;

import static com.sentiexception.auth.domain.enums.EmailCodeScene.*;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "DL_EMAIL_TEST_REDIS_PORT", matches = "[0-9]+")
class EmailCodeRedisTests {
    private static LettuceConnectionFactory connections;
    private final EmailCodeTarget target = new EmailCodeTarget(REGISTER, 1, 2, 0, "test@example.org");

    @BeforeAll
    static void connect() {
        connections = new LettuceConnectionFactory("127.0.0.1", Integer.parseInt(System.getenv("DL_EMAIL_TEST_REDIS_PORT")));
        connections.afterPropertiesSet();
    }

    @AfterAll
    static void close() {
        connections.destroy();
    }

    private EmailCodeStore store(int seconds) {
        var settings = new EmailCodeProperties(UUID.randomUUID().toString(), seconds, 1, 2, 3, 2);
        return new EmailCodeStore(new RedisClient(new StringRedisTemplate(connections)), settings);
    }

    @Test
    void scopedCodeHasOneConcurrentWinner() throws Exception {
        var store = store(60);
        assertTrue(store.reserve(target, "ip", "002345", "a"));
        assertFalse(store.consume(new EmailCodeTarget(RESET_PASSWORD, 1, 2, 0, target.email()), "002345"));
        assertFalse(store.consume(new EmailCodeTarget(REGISTER, 2, 2, 0, target.email()), "002345"));
        assertFalse(store.consume(new EmailCodeTarget(REGISTER, 1, 3, 0, target.email()), "002345"));
        assertFalse(store.consume(new EmailCodeTarget(REGISTER, 1, 2, 1, target.email()), "002345"));
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var results = IntStream.range(0, 12).mapToObj(i -> executor.submit(() -> store.consume(target, "002345"))).toList();
            int winners = 0;
            for (var result : results) {
                if (result.get()) winners++;
            }
            assertEquals(1, winners);
        }
    }

    @Test
    void enforcesAttemptLimitCooldownAndHourlyQuotas() {
        var store = store(60);
        assertTrue(store.reserve(target, "ip", "123456", "a"));
        assertFalse(store.reserve(target, "ip", "123456", "b"));
        assertFalse(store.consume(target, "111111"));
        assertFalse(store.consume(target, "111111"));
        assertFalse(store.consume(target, "123456"));
        var reset = new EmailCodeTarget(RESET_PASSWORD, 1, 2, 0, target.email());
        assertTrue(store.reserve(reset, "ip", "654321", "b"));
        store.cancel(reset, "b");
        assertFalse(store.consume(reset, "654321"));
        assertFalse(store.reserve(reset, "ip", "654321", "c"));
        assertTrue(store.reserve(reset, "other", "654321", "d"));
        store.cancel(reset, "d");
        assertFalse(store.reserve(reset, "other", "654321", "e"));
    }

    @Test
    void resendReplacesCodeAndLateCancellationCannotDeleteIt() throws Exception {
        var store = store(60);
        var expiring = store(1);
        assertTrue(store.reserve(target, "ip", "123456", "a"));
        assertTrue(expiring.reserve(target, "ip", "123456", "a"));
        Thread.sleep(1200);
        assertFalse(expiring.consume(target, "123456"));
        assertTrue(store.reserve(target, "ip", "654321", "b"));
        store.cancel(target, "a");
        assertFalse(store.consume(target, "123456"));
        assertTrue(store.consume(target, "654321"));
    }
}
