package com.sentiexception.auth.domain.dto;

public record ChangePasswordDTO(String currentPassword, String newPassword) {
    @Override
    public String toString() {
        return "ChangePasswordDTO";
    }
}
