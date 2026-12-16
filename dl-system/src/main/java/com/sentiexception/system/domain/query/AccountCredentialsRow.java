package com.sentiexception.system.domain.query;

import com.sentiexception.system.domain.model.AccountSnapshot;

public record AccountCredentialsRow(long userId, long schoolId, String stid, int role, int status,
                                    long authVersion, boolean mustChangePassword, String passwordHash) {
    public AccountSnapshot account() {
        return new AccountSnapshot(userId, schoolId, stid, role, status, authVersion, mustChangePassword);
    }

    @Override
    public String toString() {
        return "AccountCredentialsRow[userId=" + userId + "]";
    }
}
