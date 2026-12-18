package com.sentiexception.system.mapper;

import com.sentiexception.system.domain.model.AccountSnapshot;
import com.sentiexception.system.domain.po.NewAccountPO;
import com.sentiexception.system.domain.query.AccountCredentialsRow;
import com.sentiexception.system.domain.query.AccountProfileRow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface UserMapper {

    Long lockFirstByRole(@Param("role") int role);

    AccountCredentialsRow findCredentials(@Param("schoolId") long schoolId, @Param("stid") String stid);

    AccountSnapshot findAccount(@Param("userId") long userId);

    AccountProfileRow findProfile(@Param("userId") long userId, @Param("schoolId") long schoolId);

    int insert(NewAccountPO entity);

    Long findClassInSchool(@Param("clazzId") long clazzId, @Param("schoolId") long schoolId);

    int insertStudent(@Param("userId") long userId, @Param("clazzId") long clazzId, @Param("name") String name);

    int insertTeacher(@Param("userId") long userId, @Param("name") String name);

    int changePassword(
            @Param("userId") long userId,
            @Param("authVersion") long authVersion,
            @Param("passwordHash") String passwordHash);

    int resetPassword(
            @Param("schoolId") long schoolId,
            @Param("userId") long userId,
            @Param("passwordHash") String passwordHash);

    int setStatus(@Param("schoolId") long schoolId, @Param("userId") long userId, @Param("status") int status);
}
