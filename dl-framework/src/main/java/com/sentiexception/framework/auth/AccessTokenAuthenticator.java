package com.sentiexception.framework.auth;

import com.sentiexception.framework.context.LoginPrincipal;

@FunctionalInterface
public interface AccessTokenAuthenticator {
    LoginPrincipal authenticate(String token);
}
