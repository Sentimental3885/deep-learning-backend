package com.sentiexception.system.domain.dto;

public record CreateAccountDTO(String stid, String name, Integer role, Long clazzId, String temporaryPassword) {
    @Override
    public String toString() {
        return "CreateAccountDTO[role=" + role + "]";
    }
}
