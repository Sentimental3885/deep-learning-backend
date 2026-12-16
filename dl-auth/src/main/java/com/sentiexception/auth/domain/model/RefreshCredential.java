package com.sentiexception.auth.domain.model;

public record RefreshCredential(String sessionId, String hash) {
}
