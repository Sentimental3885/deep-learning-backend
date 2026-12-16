package com.sentiexception.auth.domain.dto;

public record LoginDTO(Long schoolId, String stid, String password) {
    @Override
    public String toString() {
        return "LoginDTO[schoolId=" + schoolId + "]";
    }
}
