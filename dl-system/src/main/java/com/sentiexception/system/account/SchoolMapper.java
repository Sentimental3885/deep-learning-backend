package com.sentiexception.system.account;

import com.sentiexception.system.account.AccountQueryService.SchoolOption;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface SchoolMapper {
    @Select("SELECT id, school_name FROM school ORDER BY school_name, id")
    List<SchoolOption> findOptions();

    @Select("SELECT id FROM school WHERE id = #{schoolId} FOR SHARE")
    Long lockSchool(long schoolId);
}
