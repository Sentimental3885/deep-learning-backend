package com.sentiexception.academic.service;

import com.sentiexception.academic.domain.vo.OfferingVO;
import com.sentiexception.academic.mapper.OfferingAccessMapper;
import com.sentiexception.common.auth.Role;
import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.framework.auth.LoginPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class OfferingAccessService {
    private final OfferingAccessMapper mapper;

    public OfferingVO requireMember(LoginPrincipal actor, long offeringId) {
        OfferingVO offering = requireSchool(actor, offeringId, false);
        switch (actor.role()) {
            case STUDENT -> requireRelation("academic_enrollment", offeringId, actor.userId());
            case TEACHER -> requireRelation("academic_offering_teacher", offeringId, actor.userId());
            case SCHOOL_ADMIN, SUPER_ADMIN -> { }
        }
        return offering;
    }

    public OfferingVO requireTeacher(LoginPrincipal actor, long offeringId) {
        if (actor.role() != Role.TEACHER) {
            throw new BizException(BizCode.FORBIDDEN);
        }
        return requireMember(actor, offeringId);
    }

    public OfferingVO requireManager(LoginPrincipal actor, long offeringId, boolean lock) {
        if (actor.role() == Role.STUDENT) {
            throw new BizException(BizCode.FORBIDDEN);
        }
        OfferingVO offering = requireSchool(actor, offeringId, lock);
        if (actor.role() == Role.TEACHER) {
            requireRelation("academic_offering_teacher", offeringId, actor.userId());
        }
        return offering;
    }

    public OfferingVO requireSchool(LoginPrincipal actor, long offeringId, boolean lock) {
        return mapper.findOffering(lock, offeringId, actor)
                .orElseThrow(() -> new BizException(BizCode.RESOURCE_NOT_FOUND));
    }

    private void requireRelation(String relation, long offeringId, long userId) {
        if (mapper.findRelation(relation, offeringId, userId).isEmpty()) {
            throw new BizException(BizCode.RESOURCE_NOT_FOUND);
        }
    }
}
