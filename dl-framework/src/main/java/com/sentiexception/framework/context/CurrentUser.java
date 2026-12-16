package com.sentiexception.framework.context;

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

    public static void set(LoginPrincipal principal) {
        PRINCIPAL.set(principal);
    }

    public static void clear() {
        PRINCIPAL.remove();
    }
}
