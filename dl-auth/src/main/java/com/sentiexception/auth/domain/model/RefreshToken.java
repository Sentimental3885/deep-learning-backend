package com.sentiexception.auth.domain.model;

public record RefreshToken(String value, String hash) {
    @Override
    public String toString() {
        return "RefreshToken";
    }
}
