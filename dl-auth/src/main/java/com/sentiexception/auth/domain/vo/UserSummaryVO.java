package com.sentiexception.auth.domain.vo;

import com.sentiexception.system.domain.model.AccountSnapshot;
import com.sentiexception.system.domain.query.AccountProfileRow;

public record UserSummaryVO(long userId, long schoolId, String stid, int role, boolean mustChangePassword,
                            String name, String majorName, String clazzName, boolean emailBound,
                            String nickname, Long avatarUploadId, String avatarUrl) {
    public static UserSummaryVO from(AccountSnapshot account, AccountProfileRow profile, String avatarUrl) {
        return new UserSummaryVO(account.userId(), account.schoolId(), account.stid(), account.role(),
                account.mustChangePassword(), profile.name(), profile.majorName(), profile.clazzName(),
                profile.emailBound(), profile.nickname(), profile.avatarUploadId(), avatarUrl);
    }
}
