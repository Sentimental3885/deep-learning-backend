package com.sentiexception.framework.auth;

import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;

public final class BearerToken {
    private BearerToken() {
    }

    public static String require(String authorization, BizCode invalid) {
        if (authorization == null || authorization.isBlank()) {
            throw new BizException(BizCode.AUTH_REQUIRED);
        }
        if (authorization.length() > 4096 || !authorization.regionMatches(true, 0, "Bearer ", 0, 7)) {
            throw new BizException(invalid);
        }
        String token = authorization.substring(7);
        if (token.isEmpty() || token.chars().anyMatch(ch -> Character.isWhitespace(ch) || ch == ',')) {
            throw new BizException(invalid);
        }
        return token;
    }
}
