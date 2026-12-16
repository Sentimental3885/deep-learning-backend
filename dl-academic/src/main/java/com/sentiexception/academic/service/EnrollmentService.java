package com.sentiexception.academic.service;

import com.sentiexception.academic.api.OfferingAssignmentCounts;
import com.sentiexception.academic.domain.dto.EnrollDTO;
import com.sentiexception.academic.domain.dto.JoinCodeDTO;
import com.sentiexception.academic.domain.vo.EnrolledStudentVO;
import com.sentiexception.academic.domain.vo.EnrollmentVO;
import com.sentiexception.academic.domain.vo.JoinCodeVO;
import com.sentiexception.academic.domain.vo.MyOfferingVO;
import com.sentiexception.academic.mapper.EnrollmentMapper;
import com.sentiexception.common.auth.Role;
import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.common.result.Page;
import com.sentiexception.framework.context.CurrentUser;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class EnrollmentService {
    private final EnrollmentMapper mapper;
    private final OfferingAccessService access;
    private final OfferingService administration;
    private final ObjectProvider<OfferingAssignmentCounts> counts;

    @Transactional
    public JoinCodeVO configureCode(long offeringId, JoinCodeDTO input) {
        access.requireManager(CurrentUser.require(), offeringId, true);
        if (input.enabled() == null || (input.enabled() && input.expiresAt() != null
                && !input.expiresAt().isAfter(Instant.now()))) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        String code = input.enabled() ? UUID.randomUUID().toString().replace("-", "").substring(0, 12)
                .toUpperCase(Locale.ROOT) : mapper.findJoinCode(offeringId).orElse(null);
        Long expiry = input.enabled() && input.expiresAt() != null ? input.expiresAt().toEpochMilli() : null;
        mapper.updateJoinCode(code, input, expiry, offeringId);
        return new JoinCodeVO(code, input.enabled(), expiry == null ? null : Instant.ofEpochMilli(expiry));
    }

    @Transactional
    public EnrollmentVO enroll(EnrollDTO input) {
        var actor = CurrentUser.require();
        String code = input.joinCode() == null ? "" : input.joinCode().strip().toUpperCase(Locale.ROOT);
        if (!code.matches("[A-F0-9]{12}")) {
            throw new BizException(BizCode.JOIN_CODE_INVALID);
        }
        var offering = mapper.findJoinTarget(code, actor)
                .orElseThrow(() -> new BizException(BizCode.JOIN_CODE_INVALID));
        long now = System.currentTimeMillis();
        if (!offering.enabled() || (offering.expiresMs() != null && offering.expiresMs() <= now)) {
            throw new BizException(BizCode.JOIN_CODE_INACTIVE);
        }
        var existing = mapper.findEnrollment(offering, actor);
        if (existing.isEmpty()) {
            mapper.enroll(offering, actor, now);
        }
        return new EnrollmentVO(offering.id(), offering.termId(), Instant.ofEpochMilli(existing.orElse(now)),
                existing.isPresent());
    }

    public Page<EnrolledStudentVO> students(long offeringId, String keyword, int page, int size) {
        access.requireManager(CurrentUser.require(), offeringId, false);
        long offset = Page.offset(page, size);
        String match = "%" + keyword.strip() + "%";
        long count = mapper.countStudents(offeringId, match);
        var items = mapper.findStudents(offeringId, match, size, offset);
        return new Page<>(items, count, page, size);
    }

    public Page<MyOfferingVO> myOfferings(Long termId, int page, int size) {
        long offset = Page.offset(page, size);
        var actor = CurrentUser.require();
        boolean student = actor.role() == Role.STUDENT;
        OfferingAssignmentCounts assignmentCounts = student ? counts.getIfAvailable() : null;
        long count = mapper.countMyOfferings(student, actor, termId);
        var items = mapper.findMyOfferingIds(student, actor, termId, size, offset).stream().map(id -> {
                    var row = administration.details(id);
                    return new MyOfferingVO(id, row.courseName(), row.termId(), row.termName(), row.teachers(),
                            assignmentCounts == null ? null : assignmentCounts.pending(actor, id));
                }).toList();
        return new Page<>(items, count, page, size);
    }
}
