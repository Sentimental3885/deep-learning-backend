package com.sentiexception.auth.domain.dto;

public record BindEmailCodeDTO(String currentPassword, String email) {
    @Override
    public String toString() {
        return "BindEmailCodeDTO[redacted]";
    }
}
