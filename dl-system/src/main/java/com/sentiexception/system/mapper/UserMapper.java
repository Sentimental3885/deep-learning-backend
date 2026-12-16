package com.sentiexception.system.mapper;

import com.sentiexception.system.domain.model.AccountSnapshot;
import com.sentiexception.system.domain.po.NewAccountPO;
import com.sentiexception.system.domain.query.AccountCredentialsRow;
import org.apache.ibatis.annotations.*;

@Mapper
public interface UserMapper {
    String ACCOUNT_COLUMNS = "id AS user_id, school_id, stid, role, status, auth_version, must_change_password";

    @Select("SELECT " + ACCOUNT_COLUMNS + ", password_hash FROM `user` WHERE school_id = #{schoolId} AND stid = #{stid}")
    AccountCredentialsRow findCredentials(@Param("schoolId") long schoolId, @Param("stid") String stid);

    @Select("SELECT " + ACCOUNT_COLUMNS + " FROM `user` WHERE id = #{userId}")
    AccountSnapshot findAccount(long userId);

    @Insert("""
            INSERT INTO `user` (school_id, stid, password_hash, role, must_change_password)
            VALUES (#{schoolId}, #{stid}, #{passwordHash}, #{role}, 1)
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(NewAccountPO account);

    @Select("""
            SELECT c.id FROM clazz c
            JOIN major m ON m.id = c.major_id AND m.school_id = c.school_id
            WHERE c.id = #{clazzId} AND c.school_id = #{schoolId}
            FOR UPDATE
            """)
    Long findClassInSchool(@Param("clazzId") long clazzId, @Param("schoolId") long schoolId);

    @Insert("INSERT INTO student (user_id, clazz_id, name) VALUES (#{userId}, #{clazzId}, #{name})")
    int insertStudent(@Param("userId") long userId, @Param("clazzId") long clazzId, @Param("name") String name);

    @Insert("INSERT INTO teacher (user_id, name) VALUES (#{userId}, #{name})")
    int insertTeacher(@Param("userId") long userId, @Param("name") String name);

    @Update("""
            UPDATE `user`
            SET password_hash = #{passwordHash}, must_change_password = 0, auth_version = auth_version + 1
            WHERE id = #{userId} AND auth_version = #{authVersion} AND status = 0
            """)
    int changePassword(@Param("userId") long userId, @Param("authVersion") long authVersion,
                       @Param("passwordHash") String passwordHash);

    @Update("""
            UPDATE `user`
            SET password_hash = #{passwordHash}, must_change_password = 1, auth_version = auth_version + 1
            WHERE id = #{userId} AND school_id = #{schoolId} AND role IN (2, 3)
            """)
    int resetPassword(@Param("schoolId") long schoolId, @Param("userId") long userId,
                      @Param("passwordHash") String passwordHash);

    @Update("""
            UPDATE `user` SET status = #{status}, auth_version = auth_version + 1
            WHERE id = #{userId} AND school_id = #{schoolId} AND role IN (2, 3)
            """)
    int setStatus(@Param("schoolId") long schoolId, @Param("userId") long userId, @Param("status") int status);
}
