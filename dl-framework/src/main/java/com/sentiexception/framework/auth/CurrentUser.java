package com.sentiexception.framework.auth;

import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;

public final class CurrentUser {
    private static final ThreadLocal<LoginPrincipal> PRINCIPAL = new ThreadLocal<>();

    private CurrentUser() {
    }

    public static LoginPrincipal require() {
        LoginPrincipal principal = PRINCIPAL.get();
        if (principal == null) {
            throw new BizException(BizCode.AUTH_REQUIRED);
        }
        return principal;
    }

    static void set(LoginPrincipal principal) {
        PRINCIPAL.set(principal);
    }

    static void clear() {
        PRINCIPAL.remove();
    }
}
