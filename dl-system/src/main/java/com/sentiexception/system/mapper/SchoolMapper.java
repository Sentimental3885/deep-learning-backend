package com.sentiexception.system.mapper;

import com.sentiexception.system.domain.vo.SchoolOptionVO;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface SchoolMapper {

    List<SchoolOptionVO> findOptions();

    Long findIdByName(@Param("name") String name);

    int insertSchool(@Param("name") String name);

    Long lockSchool(@Param("schoolId") long schoolId);
}
