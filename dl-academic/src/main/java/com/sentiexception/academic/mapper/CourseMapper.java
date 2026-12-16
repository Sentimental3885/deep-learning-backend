package com.sentiexception.academic.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.sentiexception.academic.domain.po.CoursePO;
import com.sentiexception.academic.domain.vo.CourseVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface CourseMapper extends BaseMapper<CoursePO> {

    IPage<CourseVO> findCourses(IPage<CourseVO> page, @Param("school") long school, @Param("match") String match);

    int updateCourse(
            @Param("id") Long id,
            @Param("code") String code,
            @Param("name") String name,
            @Param("description") String description,
            @Param("schoolId") long schoolId);
}
