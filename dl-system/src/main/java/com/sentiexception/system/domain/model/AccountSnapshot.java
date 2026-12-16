package com.sentiexception.system.domain.model;

import com.sentiexception.common.auth.Role;

public record AccountSnapshot(long userId, long schoolId, String stid, int role, int status,
                              long authVersion, boolean mustChangePassword) {
    public boolean enabled() {
        return status == 0;
    }

    public Role accountRole() {
        return Role.fromCode(role);
    }
}
