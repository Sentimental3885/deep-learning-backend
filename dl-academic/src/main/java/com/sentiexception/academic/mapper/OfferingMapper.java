package com.sentiexception.academic.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.sentiexception.academic.domain.po.OfferingPO;
import com.sentiexception.academic.domain.vo.TeacherVO;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface OfferingMapper extends BaseMapper<OfferingPO> {

    List<TeacherVO> findTeachers(@Param("id") long id);

    Long countActiveTeachers(@Param("teachers") List<Long> teachers, @Param("school") long school);

    int deleteTeachers(@Param("offeringId") long offeringId);

    int insertTeacher(@Param("offeringId") long offeringId, @Param("teacher") long teacher);

    Optional<Long> findTerm(
            @Param("id") long id,
            @Param("schoolId") long schoolId);

    Optional<Long> findCourse(
            @Param("id") long id,
            @Param("schoolId") long schoolId);

    Long countOfferings(@Param("school") long school, @Param("termId") Long termId);

    List<Long> findOfferingIds(
            @Param("school") long school,
            @Param("termId") Long termId,
            @Param("size") int size,
            @Param("offset") long offset);
}
