package com.sentiexception.auth.domain.dto;

public record VerifyEmailDTO(String email, String code) {
    @Override
    public String toString() {
        return "VerifyEmailDTO[redacted]";
    }
}
