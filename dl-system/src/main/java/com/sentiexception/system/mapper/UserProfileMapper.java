package com.sentiexception.system.mapper;

import com.sentiexception.system.domain.query.UserProfileRow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface UserProfileMapper {
    UserProfileRow find(@Param("userId") long userId, @Param("schoolId") long schoolId);

    Long lockUser(@Param("userId") long userId, @Param("schoolId") long schoolId, @Param("version") long version);

    void ensureProfile(@Param("userId") long userId);

    void updateText(@Param("userId") long userId, @Param("nickname") String nickname, @Param("bio") String bio);

    void updateStudentGender(@Param("userId") long userId, @Param("gender") int gender);

    void updateTeacherGender(@Param("userId") long userId, @Param("gender") int gender);

    Long avatar(@Param("userId") long userId);

    void setAvatar(@Param("userId") long userId, @Param("uploadId") Long uploadId);
}
