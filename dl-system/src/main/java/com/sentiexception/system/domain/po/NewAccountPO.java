package com.sentiexception.system.domain.po;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;

@Getter
@RequiredArgsConstructor
public final class NewAccountPO {
    @Setter
    private Long id;
    private final long schoolId;
    private final String stid;
    private final String passwordHash;
    private final int role;
}
