package com.sentiexception.academic.mapper;

import com.sentiexception.academic.domain.vo.OfferingVO;
import com.sentiexception.framework.context.LoginPrincipal;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface OfferingAccessMapper {

    Optional<Long> findEnrollment(
            @Param("offeringId") long offeringId,
            @Param("userId") long userId);

    Optional<Long> findTeacher(
            @Param("offeringId") long offeringId,
            @Param("userId") long userId);

    Optional<OfferingVO> findOffering(
            @Param("lock") boolean lock,
            @Param("offeringId") long offeringId,
            @Param("actor") LoginPrincipal actor);
}
