package com.sentiexception.auth.domain.vo;

import com.sentiexception.system.domain.model.AccountSnapshot;

public record UserSummaryVO(long userId, long schoolId, String stid, int role, boolean mustChangePassword) {
    public static UserSummaryVO from(AccountSnapshot account) {
        return new UserSummaryVO(account.userId(), account.schoolId(), account.stid(), account.role(),
                account.mustChangePassword());
    }
}
