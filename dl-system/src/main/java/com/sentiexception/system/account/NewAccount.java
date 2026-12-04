package com.sentiexception.system.account;

import lombok.Getter;
import lombok.Setter;

@Getter
public final class NewAccount {
    @Setter
    private Long id;
    private final long schoolId;
    private final String stid;
    private final String passwordHash;
    private final int role;

    NewAccount(long schoolId, String stid, String passwordHash, int role) {
        this.schoolId = schoolId;
        this.stid = stid;
        this.passwordHash = passwordHash;
        this.role = role;
    }
}
