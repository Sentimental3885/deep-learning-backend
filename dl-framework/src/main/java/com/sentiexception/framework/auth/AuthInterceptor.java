package com.sentiexception.framework.auth;

import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.AsyncHandlerInterceptor;

import java.util.Arrays;

public final class AuthInterceptor implements AsyncHandlerInterceptor {
    private final AccessTokenAuthenticator authenticator;

    public AuthInterceptor(AccessTokenAuthenticator authenticator) {
        this.authenticator = authenticator;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        CurrentUser.clear();
        if (!(handler instanceof HandlerMethod method)) {
            return true;
        }
        if (method.hasMethodAnnotation(PublicApi.class) || method.hasMethodAnnotation(RefreshApi.class)) {
            return true;
        }
        String token = BearerToken.require(request.getHeader(HttpHeaders.AUTHORIZATION), BizCode.ACCESS_TOKEN_INVALID);
        LoginPrincipal principal = authenticator.authenticate(token);
        RequireRole required = method.getMethodAnnotation(RequireRole.class);
        if (required != null && !Arrays.asList(required.value()).contains(principal.role())) {
            throw new BizException(BizCode.FORBIDDEN);
        }
        if (principal.mustChangePassword() && !method.hasMethodAnnotation(AllowPasswordChangeRequired.class)) {
            throw new BizException(BizCode.PASSWORD_CHANGE_REQUIRED);
        }
        CurrentUser.set(principal);
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception exception) {
        CurrentUser.clear();
    }

    @Override
    public void afterConcurrentHandlingStarted(HttpServletRequest request, HttpServletResponse response,
                                               Object handler) {
        CurrentUser.clear();
    }

    static void validate(HandlerMethod method) {
        boolean publicApi = method.hasMethodAnnotation(PublicApi.class);
        boolean refreshApi = method.hasMethodAnnotation(RefreshApi.class);
        RequireRole roles = method.getMethodAnnotation(RequireRole.class);
        boolean allowsRestricted = method.hasMethodAnnotation(AllowPasswordChangeRequired.class);
        if ((publicApi && refreshApi)
                || ((publicApi || refreshApi) && (roles != null || allowsRestricted))
                || (roles != null && roles.value().length == 0)) {
            throw new IllegalStateException("Invalid authentication annotations: " + method);
        }
    }
}
