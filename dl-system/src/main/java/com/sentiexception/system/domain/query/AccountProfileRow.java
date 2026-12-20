package com.sentiexception.system.domain.query;

public record AccountProfileRow(String name, String majorName, String clazzName, boolean emailBound,
                                String nickname, Long avatarUploadId) {}
