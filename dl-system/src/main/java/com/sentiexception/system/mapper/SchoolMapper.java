package com.sentiexception.system.mapper;

import com.sentiexception.system.domain.vo.SchoolOptionVO;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface SchoolMapper {
    @Select("SELECT id, school_name FROM school ORDER BY school_name, id")
    List<SchoolOptionVO> findOptions();

    @Select("SELECT id FROM school WHERE id = #{schoolId} FOR SHARE")
    Long lockSchool(long schoolId);
}
