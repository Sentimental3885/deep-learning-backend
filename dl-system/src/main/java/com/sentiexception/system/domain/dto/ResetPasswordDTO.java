package com.sentiexception.system.domain.dto;

public record ResetPasswordDTO(String temporaryPassword) {
    @Override
    public String toString() {
        return "ResetPasswordDTO";
    }
}
