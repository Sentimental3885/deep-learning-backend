package com.sentiexception.academic.mapper;

import com.sentiexception.academic.domain.dto.JoinCodeDTO;
import com.sentiexception.academic.domain.query.JoinTarget;
import com.sentiexception.academic.domain.vo.EnrolledStudentVO;
import com.sentiexception.framework.context.LoginPrincipal;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface EnrollmentMapper {

    Optional<String> findJoinCode(@Param("offeringId") long offeringId);

    int updateJoinCode(
            @Param("code") String code,
            @Param("input") JoinCodeDTO input,
            @Param("expiry") Long expiry,
            @Param("offeringId") long offeringId);

    Optional<JoinTarget> findJoinTarget(@Param("code") String code, @Param("actor") LoginPrincipal actor);

    Optional<Long> findEnrollment(@Param("offering") JoinTarget offering, @Param("actor") LoginPrincipal actor);

    int enroll(
            @Param("offering") JoinTarget offering,
            @Param("actor") LoginPrincipal actor,
            @Param("now") long now);

    Long countStudents(@Param("offeringId") long offeringId, @Param("match") String match);

    List<EnrolledStudentVO> findStudents(
            @Param("offeringId") long offeringId,
            @Param("match") String match,
            @Param("size") int size,
            @Param("offset") long offset);

    Long countMyOfferings(
            @Param("student") boolean student,
            @Param("actor") LoginPrincipal actor,
            @Param("termId") Long termId);

    List<Long> findMyOfferingIds(
            @Param("student") boolean student,
            @Param("actor") LoginPrincipal actor,
            @Param("termId") Long termId,
            @Param("size") int size,
            @Param("offset") long offset);
}
