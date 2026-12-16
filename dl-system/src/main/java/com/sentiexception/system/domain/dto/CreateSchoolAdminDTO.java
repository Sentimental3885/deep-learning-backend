package com.sentiexception.system.domain.dto;

public record CreateSchoolAdminDTO(String stid, String temporaryPassword) {
    @Override
    public String toString() {
        return "CreateSchoolAdminDTO[redacted]";
    }
}
