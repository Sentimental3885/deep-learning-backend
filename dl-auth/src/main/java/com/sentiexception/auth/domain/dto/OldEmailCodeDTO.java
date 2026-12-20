package com.sentiexception.auth.domain.dto;

public record OldEmailCodeDTO(String currentPassword) {
    @Override
    public String toString() {
        return "OldEmailCodeDTO[redacted]";
    }
}
