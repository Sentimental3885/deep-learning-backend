package com.sentiexception.system.domain.query;

import com.sentiexception.file.domain.model.DefaultAvatar;

public record UserProfileRow(long userId, long schoolId, String schoolName, String stid, int role,
                            String name, String majorName, String clazzName, String title, Integer gender,
                            String nickname, String bio, Long avatarUploadId, boolean emailBound, String maskedEmail) {
    public UserProfileRow {
        avatarUploadId = DefaultAvatar.resolve(avatarUploadId);
    }
}
