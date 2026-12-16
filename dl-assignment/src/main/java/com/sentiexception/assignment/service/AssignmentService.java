package com.sentiexception.assignment.service;

import com.sentiexception.academic.service.OfferingAccessService;
import com.sentiexception.assignment.domain.dto.AssignmentSaveDTO;
import com.sentiexception.assignment.domain.enums.AssignmentType;
import com.sentiexception.assignment.domain.po.AssignmentPO;
import com.sentiexception.assignment.domain.query.AssignmentDetailRow;
import com.sentiexception.assignment.domain.query.AssignmentRow;
import com.sentiexception.assignment.domain.vo.AssignmentVO;
import com.sentiexception.assignment.mapper.AssignmentMapper;
import com.sentiexception.common.auth.Role;
import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.common.result.Page;
import com.sentiexception.framework.context.CurrentUser;
import java.math.BigDecimal;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AssignmentService {
    private final AssignmentMapper mapper;
    private final OfferingAccessService access;

    public Page<AssignmentVO> list(long offeringId, AssignmentType type, int page, int size) {
        long offset = Page.offset(page, size);
        var actor = CurrentUser.require();
        access.requireMember(actor, offeringId);
        String kind = type == null ? null : type.name();
        boolean student = actor.role() == Role.STUDENT;
        long total = mapper.countAssignments(offeringId, student, kind);
        var items = mapper.findAssignments(student, actor, offeringId, kind, size, offset).stream().map(AssignmentDetailRow::view).toList();
        return new Page<>(items, total, page, size);
    }

    public AssignmentVO get(long offeringId, long assignmentId) {
        var actor = CurrentUser.require();
        access.requireMember(actor, offeringId);
        return mapper.findAssignment(actor, offeringId, assignmentId).map(AssignmentDetailRow::view)
                .orElseThrow(() -> new BizException(BizCode.RESOURCE_NOT_FOUND));
    }

    @Transactional
    public AssignmentVO create(long offeringId, AssignmentSaveDTO input) {
        access.requireManager(CurrentUser.require(), offeringId, true);
        validate(input);
        var entity = AssignmentPO.builder()
                .offeringId(offeringId)
                .type(input.type().name())
                .title(input.title().strip())
                .requirements(input.requirements())
                .submissionInstructions(input.submissionInstructions())
                .gradingInstructions(input.gradingInstructions())
                .dueAtMs(input.dueAt().toEpochMilli())
                .maxScore(input.maxScore())
                .build();
        mapper.insert(entity);
        long generatedId = entity.getId();
        return get(offeringId, generatedId);
    }

    @Transactional
    public AssignmentVO update(long offeringId, long assignmentId, AssignmentSaveDTO input) {
        access.requireManager(CurrentUser.require(), offeringId, true);
        validate(input);
        var assignment = require(offeringId, assignmentId, false, true);
        if (assignment.publishedAtMs() != null) {
            throw new BizException(BizCode.BUSINESS_CONFLICT, "已发布的作业不可编辑");
        }
        if (assignment.type() != input.type()) {
            throw new BizException(BizCode.BUSINESS_CONFLICT, "创建后不可更改作业类型");
        }
        mapper.updateAssignment(assignmentId, input);
        return get(offeringId, assignmentId);
    }

    @Transactional
    public AssignmentVO publish(long offeringId, long assignmentId) {
        access.requireManager(CurrentUser.require(), offeringId, true);
        var assignment = require(offeringId, assignmentId, false, true);
        if (assignment.publishedAtMs() == null) {
            long now = System.currentTimeMillis();
            if (assignment.dueAtMs() <= now) {
                throw new BizException(BizCode.SUBMISSION_CLOSED);
            }
            mapper.publish(assignmentId, now);
        }
        return get(offeringId, assignmentId);
    }

    AssignmentRow require(long offeringId, long id, boolean published, boolean lock) {
        return mapper.findById(lock, id, offeringId, published)
                .orElseThrow(() -> new BizException(BizCode.RESOURCE_NOT_FOUND));
    }

    private static void validate(AssignmentSaveDTO input) {
        if (input.type() == null || input.title() == null || input.title().isBlank()
                || input.title().length() > 128 || input.dueAt() == null || input.maxScore() == null
                || input.maxScore().signum() <= 0 || !scoreFits(input.maxScore())
                || tooLong(input.requirements()) || tooLong(input.submissionInstructions())
                || tooLong(input.gradingInstructions())) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
    }

    static boolean tooLong(String text) {
        return text != null && text.length() > 8000;
    }

    static boolean scoreFits(BigDecimal score) {
        return score.compareTo(new BigDecimal("9999999.99")) <= 0 && score.stripTrailingZeros().scale() <= 2;
    }
}
