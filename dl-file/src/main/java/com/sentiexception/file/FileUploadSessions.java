package com.sentiexception.file;

import com.sentiexception.file.config.FileUploadProperties;
import com.sentiexception.file.domain.entity.UploadSession;
import com.sentiexception.infrastructure.redis.RedisClient;
import com.sentiexception.infrastructure.redis.RedisKeys;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
class FileUploadSessions {

    private static final DefaultRedisScript<Long> CREATE = new DefaultRedisScript<>("""
            if redis.call('EXISTS', KEYS[1]) == 1 then return 0 end
            redis.call('HSET', KEYS[1],
                'userId', ARGV[1], 'originalFilename', ARGV[2], 'expectedSha256', ARGV[3],
                'expectedSize', ARGV[4], 'expectedMimeType', ARGV[5], 'tempObjectKey', ARGV[6],
                'createdAt', ARGV[7], 'status', '0')
            redis.call('PEXPIRE', KEYS[1], ARGV[8])
            return 1
            """, Long.class);

    private static final DefaultRedisScript<Long> ACQUIRE_CONFIRMATION = new DefaultRedisScript<>("""
            if redis.call('HGET', KEYS[1], 'userId') ~= ARGV[1] then return -1 end
            local status = redis.call('HGET', KEYS[1], 'status')
            if status == '1' or status == '2' then return tonumber(status) end
            local clock = redis.call('TIME')
            local now = clock[1] * 1000 + math.floor(clock[2] / 1000)
            if status == '3' then
                local started = tonumber(redis.call('HGET', KEYS[1], 'confirmingAt')) or 0
                if now - started < tonumber(ARGV[3]) then return 3 end
            end
            redis.call('HSET', KEYS[1], 'status', '3', 'confirmToken', ARGV[2], 'confirmingAt', now)
            redis.call('PEXPIRE', KEYS[1], ARGV[4])
            return 0
            """, Long.class);

    private static final DefaultRedisScript<Long> END_CONFIRMATION = new DefaultRedisScript<>("""
            if redis.call('HGET', KEYS[1], 'confirmToken') ~= ARGV[1] then return 0 end
            redis.call('HSET', KEYS[1], 'status', ARGV[2])
            redis.call('HDEL', KEYS[1], 'confirmToken', 'confirmingAt')
            return 1
            """, Long.class);

    private static final DefaultRedisScript<Long> RECORD_SUCCESS = new DefaultRedisScript<>("""
            if redis.call('HGET', KEYS[1], 'userId') ~= ARGV[1] then return 0 end
            redis.call('HSET', KEYS[1], 'status', '1', 'uploadId', ARGV[2])
            redis.call('HDEL', KEYS[1], 'confirmToken', 'confirmingAt')
            redis.call('PEXPIRE', KEYS[1], ARGV[3])
            return 1
            """, Long.class);

    private static final DefaultRedisScript<Long> CANCEL = new DefaultRedisScript<>("""
            if redis.call('HGET', KEYS[1], 'userId') ~= ARGV[1] then return -1 end
            local status = redis.call('HGET', KEYS[1], 'status')
            if status ~= '0' then return tonumber(status) end
            redis.call('HSET', KEYS[1], 'status', '2')
            return 0
            """, Long.class);

    private final RedisClient redis;
    private final FileUploadProperties properties;

    void create(String sessionId, UploadSession session) {
        Long result = redis.execute(CREATE, keys(sessionId),
                Long.toString(session.userId()), session.originalFilename(), session.expectedSha256(),
                Long.toString(session.expectedSize()), session.expectedMimeType(), session.tempObjectKey(),
                Long.toString(System.currentTimeMillis()), sessionTtlMillis());
        if (!Long.valueOf(1).equals(result)) {
            throw new IllegalStateException("未能创建文件上传会话");
        }
    }

    UploadSession find(String sessionId, long userId) {
        Map<String, String> fields = redis.hgetAll(key(sessionId));
        if (!Long.toString(userId).equals(fields.get("userId"))) {
            return null;
        }
        return new UploadSession(userId, fields.get("originalFilename"), fields.get("expectedSha256"),
                Long.parseLong(fields.get("expectedSize")), fields.get("expectedMimeType"),
                fields.get("tempObjectKey"));
    }

    Transition acquireConfirmation(String sessionId, long userId, String token) {
        return Transition.from(redis.execute(ACQUIRE_CONFIRMATION, keys(sessionId),
                Long.toString(userId), token, Long.toString(properties.confirmingTimeout().toMillis()),
                sessionTtlMillis()));
    }

    boolean endConfirmation(String sessionId, String token, boolean failed) {
        Long result = redis.execute(END_CONFIRMATION, keys(sessionId), token, failed ? "2" : "0");
        return Long.valueOf(1).equals(result);
    }

    void recordSuccess(String sessionId, long userId, long uploadId) {
        redis.execute(RECORD_SUCCESS, keys(sessionId),
                Long.toString(userId), Long.toString(uploadId), sessionTtlMillis());
    }

    Transition cancel(String sessionId, long userId) {
        return Transition.from(redis.execute(CANCEL, keys(sessionId), Long.toString(userId)));
    }

    private String sessionTtlMillis() {
        return Long.toString(properties.sessionTtl().toMillis());
    }

    private static List<String> keys(String sessionId) {
        return List.of(key(sessionId));
    }

    private static String key(String sessionId) {
        return RedisKeys.build("file", "session", sessionId);
    }

    enum Transition {
        INVALID, ACCEPTED, SUCCESS, FAILED, CONFIRMING;

        static Transition from(Long result) {
            if (result == null) {
                throw new IllegalStateException("文件上传会话操作未返回结果");
            }
            return switch (result.intValue()) {
                case -1 -> INVALID;
                case 0 -> ACCEPTED;
                case 1 -> SUCCESS;
                case 2 -> FAILED;
                case 3 -> CONFIRMING;
                default -> throw new IllegalStateException("未知的文件上传会话状态 " + result);
            };
        }
    }
}
