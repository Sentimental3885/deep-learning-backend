package com.sentiexception.system.domain.vo;

public record UserProfileVO(long userId, long schoolId, String schoolName, String stid, int role,
                            String name, String majorName, String clazzName, String title, Integer gender,
                            String nickname, String bio, Long avatarUploadId, boolean emailBound, String maskedEmail) {}
