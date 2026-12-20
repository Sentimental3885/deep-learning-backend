package com.sentiexception.auth.domain.dto;

public record ForgotPasswordDTO(Long schoolId, String stid, String email) {
    @Override
    public String toString() {
        return "ForgotPasswordDTO[redacted]";
    }
}
