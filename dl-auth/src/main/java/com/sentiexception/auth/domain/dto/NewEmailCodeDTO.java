package com.sentiexception.auth.domain.dto;

public record NewEmailCodeDTO(String oldCode, String email) {
    @Override
    public String toString() {
        return "NewEmailCodeDTO[redacted]";
    }
}
