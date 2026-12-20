package com.sentiexception.auth.domain.dto;

public record ResetPasswordDTO(Long schoolId, String stid, String email, String code, String newPassword) {
    @Override
    public String toString() {
        return "ResetPasswordDTO[redacted]";
    }
}
