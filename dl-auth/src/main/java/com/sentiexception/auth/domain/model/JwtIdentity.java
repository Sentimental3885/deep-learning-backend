package com.sentiexception.auth.domain.model;

public record JwtIdentity(long userId, String sessionId) {
}
