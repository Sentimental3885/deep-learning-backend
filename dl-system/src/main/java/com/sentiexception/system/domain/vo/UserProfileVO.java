package com.sentiexception.system.domain.vo;

import com.sentiexception.system.domain.query.UserProfileRow;

public record UserProfileVO(long userId, long schoolId, String schoolName, String stid, int role,
                            String name, String majorName, String clazzName, String title, Integer gender,
                            String nickname, String bio, Long avatarUploadId, String avatarUrl,
                            boolean emailBound, String maskedEmail) {
    public static UserProfileVO from(UserProfileRow row, String avatarUrl) {
        return new UserProfileVO(row.userId(), row.schoolId(), row.schoolName(), row.stid(), row.role(),
                row.name(), row.majorName(), row.clazzName(), row.title(), row.gender(), row.nickname(),
                row.bio(), row.avatarUploadId(), avatarUrl, row.emailBound(), row.maskedEmail());
    }
}
