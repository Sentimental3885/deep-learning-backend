package com.sentiexception.framework.auth;

@FunctionalInterface
public interface AccessTokenAuthenticator {
    LoginPrincipal authenticate(String token);
}
