package com.sentiexception.auth.service;

import com.sentiexception.auth.config.EmailCodeProperties;
import com.sentiexception.auth.domain.model.EmailCodeTarget;
import com.sentiexception.infrastructure.hash.HashUtils;
import com.sentiexception.infrastructure.redis.RedisClient;
import com.sentiexception.infrastructure.redis.RedisKeys;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class EmailCodeStore {
    private final RedisClient redis;
    private final EmailCodeProperties settings;

    // 单次原子预留，邮箱与 IP 配额跨场景共享。重发覆盖旧摘要和失败计数。
    private static final RedisScript<Long> RESERVE = RedisScript.of("""
            if redis.call('exists', KEYS[2]) == 1
                or tonumber(redis.call('get', KEYS[3]) or 0) >= tonumber(ARGV[5])
                or tonumber(redis.call('get', KEYS[4]) or 0) >= tonumber(ARGV[6]) then return 0 end
            for i = 3, 4 do
                if redis.call('incr', KEYS[i]) == 1 then redis.call('expire', KEYS[i], 3600) end
            end
            redis.call('set', KEYS[2], ARGV[1], 'EX', ARGV[4])
            redis.call('hset', KEYS[1], 'id', ARGV[1], 'digest', ARGV[2], 'fail', 0)
            redis.call('expire', KEYS[1], ARGV[3])
            return 1
            """, Long.class);

    private static final RedisScript<Long> CONSUME = RedisScript.of("""
            local digest = redis.call('hget', KEYS[1], 'digest')
            if not digest then return 0 end
            if digest == ARGV[1] then return redis.call('del', KEYS[1]) end
            if redis.call('hincrby', KEYS[1], 'fail', 1) >= tonumber(ARGV[2]) then
                redis.call('del', KEYS[1])
            end
            return 0
            """, Long.class);

    // 仅撤销本次发送，避免慢请求失败后清掉后续验证码。保留小时配额，限制故障期间的重试。
    private static final RedisScript<Long> CANCEL = RedisScript.of("""
            if redis.call('hget', KEYS[1], 'id') == ARGV[1] then redis.call('del', KEYS[1]) end
            if redis.call('get', KEYS[2]) == ARGV[1] then redis.call('del', KEYS[2]) end
            return 1
            """, Long.class);

    boolean reserve(EmailCodeTarget target, String ip, String code, String id) {
        var key = key(target);
        return Long.valueOf(1).equals(redis.execute(RESERVE,
                List.of(key, key + ":cooldown", RedisKeys.build("email-code", "address", hash(target.email())),
                        RedisKeys.build("email-code", "ip", hash(ip))),
                id, hash(key + ":" + code), String.valueOf(settings.ttlSeconds()),
                String.valueOf(settings.cooldownSeconds()), String.valueOf(settings.emailHourlyLimit()),
                String.valueOf(settings.ipHourlyLimit())));
    }

    boolean consume(EmailCodeTarget target, String code) {
        var key = key(target);
        return Long.valueOf(1).equals(redis.execute(CONSUME, List.of(key),
                hash(key + ":" + code), String.valueOf(settings.attempts())));
    }

    void cancel(EmailCodeTarget target, String id) {
        var key = key(target);
        redis.execute(CANCEL, List.of(key, key + ":cooldown"), id);
    }

    private String key(EmailCodeTarget target) {
        return RedisKeys.build("email-code", target.scene().name(), hash(target.schoolId() + ":"
                + target.subjectId() + ":" + target.version() + ":" + target.sessionId() + ":" + target.email()));
    }

    private String hash(String value) {
        return HashUtils.hmacSha256Hex(value, settings.secret());
    }
}
