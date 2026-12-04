package com.sentiexception.auth;

import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.infrastructure.redis.RedisClient;
import com.sentiexception.infrastructure.redis.RedisKeys;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;

@Component
class LoginRateLimiter {
    private final RedisClient redis;
    private final AuthProperties config;

    LoginRateLimiter(RedisClient redis, AuthProperties config) {
        this.redis = redis;
        this.config = config;
    }

    void checkIp(String remoteAddress) {
        check(RedisKeys.build("auth", "login", "ip", RefreshTokenService.hash(remoteAddress)), config.ipAttempts());
    }

    void checkAccount(long userId) {
        check(RedisKeys.build("auth", "login", "user", Long.toString(userId)), config.accountAttempts());
    }

    private void check(String key, int limit) {
        try {
            if (redis.incrWithTtl(key, config.loginWindow()) > limit) {
                throw new BizException(BizCode.LOGIN_RATE_LIMITED);
            }
        } catch (DataAccessException exception) {
            throw new BizException(BizCode.AUTH_UNAVAILABLE, exception);
        }
    }
}
