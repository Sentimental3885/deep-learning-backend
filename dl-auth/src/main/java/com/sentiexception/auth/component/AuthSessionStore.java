package com.sentiexception.auth.component;

import com.sentiexception.auth.domain.model.AuthSession;
import com.sentiexception.common.auth.Role;
import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.infrastructure.redis.RedisClient;
import com.sentiexception.infrastructure.redis.RedisKeys;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class AuthSessionStore {
    private static final DefaultRedisScript<Long> CREATE = new DefaultRedisScript<>("""
            if redis.call('EXISTS', KEYS[1]) == 1 then return 0 end
            redis.call('HSET', KEYS[1], 'userId', ARGV[1], 'schoolId', ARGV[2],
                'role', ARGV[3], 'authVersion', ARGV[4], 'mustChangePassword', ARGV[5],
                'createdAt', ARGV[6], 'refreshedAt', ARGV[6], 'expiresAt', ARGV[7], 'refreshHash', ARGV[8])
            redis.call('EXPIREAT', KEYS[1], ARGV[7])
            return 1
            """, Long.class);
    private static final DefaultRedisScript<Long> ROTATE = new DefaultRedisScript<>("""
            local current = redis.call('HGET', KEYS[1], 'refreshHash')
            local expires = redis.call('HGET', KEYS[1], 'expiresAt')
            if not current or not expires or tonumber(expires) <= tonumber(ARGV[3]) then return 0 end
            if current ~= ARGV[1] then return -1 end
            redis.call('HSET', KEYS[1], 'refreshHash', ARGV[2], 'refreshedAt', ARGV[3])
            return 1
            """, Long.class);
    private static final DefaultRedisScript<Long> LOGOUT = new DefaultRedisScript<>("""
            local current = redis.call('HGET', KEYS[1], 'refreshHash')
            if not current then return 0 end
            if current ~= ARGV[1] then return -1 end
            return redis.call('DEL', KEYS[1])
            """, Long.class);

    private final RedisClient redis;

    public void create(AuthSession session, Instant now, String refreshHash) {
        long result = execute(CREATE, session.id(), Long.toString(session.userId()), Long.toString(session.schoolId()),
                Integer.toString(session.role().code()), Long.toString(session.authVersion()),
                session.mustChangePassword() ? "1" : "0", Long.toString(now.getEpochSecond()),
                Long.toString(session.expiresAt().getEpochSecond()), refreshHash);
        if (result != 1) {
            throw new BizException(BizCode.AUTH_UNAVAILABLE);
        }
    }

    public AuthSession require(String id, Instant now) {
        Map<String, String> fields = callRedis(() -> redis.hgetAll(key(id)));
        if (fields.isEmpty()) {
            throw new BizException(BizCode.SESSION_EXPIRED);
        }
        try {
            Instant expiresAt = Instant.ofEpochSecond(Long.parseLong(fields.get("expiresAt")));
            String mustChangePassword = fields.get("mustChangePassword");
            if (!expiresAt.isAfter(now) || !("0".equals(mustChangePassword) || "1".equals(mustChangePassword))) {
                throw new BizException(BizCode.SESSION_EXPIRED);
            }
            return new AuthSession(id, Long.parseLong(fields.get("userId")), Long.parseLong(fields.get("schoolId")),
                    Role.fromCode(Integer.parseInt(fields.get("role"))), Long.parseLong(fields.get("authVersion")),
                    "1".equals(mustChangePassword), expiresAt);
        } catch (IllegalArgumentException | java.time.DateTimeException exception) {
            throw new BizException(BizCode.SESSION_EXPIRED);
        }
    }

    public void rotate(String id, String oldHash, String newHash, Instant now) {
        long result = execute(ROTATE, id, oldHash, newHash, Long.toString(now.getEpochSecond()));
        if (result == 0) {
            throw new BizException(BizCode.SESSION_EXPIRED);
        }
        if (result != 1) {
            throw new BizException(BizCode.REFRESH_TOKEN_INVALID);
        }
    }

    public void logout(String id, String hash) {
        if (execute(LOGOUT, id, hash) < 0) {
            throw new BizException(BizCode.REFRESH_TOKEN_INVALID);
        }
    }

    private long execute(DefaultRedisScript<Long> script, String id, String... args) {
        Long result = callRedis(() -> redis.execute(script, List.of(key(id)), args));
        if (result == null) {
            throw new BizException(BizCode.AUTH_UNAVAILABLE);
        }
        return result;
    }

    private static String key(String id) {
        return RedisKeys.build("auth", "session", id);
    }

    private static <T> T callRedis(Supplier<T> action) {
        try {
            return action.get();
        } catch (DataAccessException exception) {
            throw new BizException(BizCode.AUTH_UNAVAILABLE, exception);
        }
    }
}
