package com.sentiexception.system.domain.query;

import com.sentiexception.file.domain.model.DefaultAvatar;

public record AccountProfileRow(String name, String majorName, String clazzName, boolean emailBound,
                                String nickname, Long avatarUploadId) {
    public AccountProfileRow {
        avatarUploadId = DefaultAvatar.resolve(avatarUploadId);
    }
}
