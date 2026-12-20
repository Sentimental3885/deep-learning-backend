package com.sentiexception.auth.component;

import com.sentiexception.auth.config.AuthProperties;
import com.sentiexception.auth.service.RefreshTokenService;
import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.infrastructure.redis.RedisClient;
import com.sentiexception.infrastructure.redis.RedisKeys;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class LoginRateLimiter {
    private final RedisClient redis;
    private final AuthProperties config;

    public void checkIp(String remoteAddress) {
        check(RedisKeys.build("auth", "login", "ip", RefreshTokenService.hash(remoteAddress)), config.ipAttempts());
    }

    public void checkAccount(long userId) {
        check(RedisKeys.build("auth", "login", "user", Long.toString(userId)), config.accountAttempts());
    }

    public void checkEmailPassword(long userId) {
        check(RedisKeys.build("auth", "email", "password", Long.toString(userId)), config.accountAttempts());
    }

    public void checkRecoveryIp(String remoteAddress, boolean sending) {
        check(RedisKeys.build("auth", "recovery", sending ? "request" : "reset",
                RefreshTokenService.hash(remoteAddress)), config.ipAttempts());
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
