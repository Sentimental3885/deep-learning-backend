package com.sentiexception.assignment.service;

import com.sentiexception.academic.service.OfferingAccessService;
import com.sentiexception.assignment.domain.dto.GradeDTO;
import com.sentiexception.assignment.domain.query.GradeRow;
import com.sentiexception.assignment.domain.vo.FeedbackVO;
import com.sentiexception.assignment.mapper.GradeMapper;
import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.framework.context.CurrentUser;
import com.sentiexception.interaction.service.NotificationService;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class GradeService {
    private final GradeMapper mapper;
    private final AssignmentService assignments;
    private final OfferingAccessService access;
    private final SubmissionService submissions;
    private final NotificationService notifications;

    @Transactional
    public FeedbackVO draft(long offeringId, long assignmentId, long submissionId, GradeDTO input) {
        access.requireManager(CurrentUser.require(), offeringId, true);
        var assignment = assignments.require(offeringId, assignmentId, true, true);
        submissions.requireSubmission(assignmentId, submissionId);
        if (input.score() == null || input.score().signum() < 0 || input.score().compareTo(assignment.maxScore()) > 0
                || !AssignmentService.scoreFits(input.score()) || AssignmentService.tooLong(input.comment())) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        GradeRow old = grade(submissionId);
        if (old != null && old.publishedAtMs() != null) {
            throw new BizException(BizCode.BUSINESS_CONFLICT, "已发布的评分不可编辑");
        }
        if (old == null) {
            mapper.insertGrade(submissionId, input);
        } else {
            mapper.updateGrade(submissionId, input);
        }
        return new FeedbackVO(submissionId, input.score(), assignment.maxScore(), input.comment(), null);
    }

    @Transactional
    public FeedbackVO publish(long offeringId, long assignmentId, long submissionId) {
        access.requireManager(CurrentUser.require(), offeringId, true);
        var assignment = assignments.require(offeringId, assignmentId, true, true);
        var submission = submissions.requireSubmission(assignmentId, submissionId);
        GradeRow grade = grade(submissionId);
        if (grade == null) {
            throw new BizException(BizCode.BUSINESS_CONFLICT, "请先保存评分草稿");
        }
        long now = grade.publishedAtMs() == null ? System.currentTimeMillis() : grade.publishedAtMs();
        if (grade.publishedAtMs() == null) {
            mapper.publishGrade(now, submissionId);
            List<Long> recipients = submission.groupId() == null ? List.of(submission.userId())
                    : mapper.findRecipients(submission);
            for (long recipient : recipients) {
                notifications.gradePublished(recipient, offeringId, assignmentId, submissionId, assignment.title(), now);
            }
        }
        return new FeedbackVO(submissionId, grade.score(), assignment.maxScore(), grade.comment(),
                Instant.ofEpochMilli(now));
    }

    public FeedbackVO feedback(long offeringId, long assignmentId) {
        var actor = CurrentUser.require();
        access.requireMember(actor, offeringId);
        var assignment = assignments.require(offeringId, assignmentId, true, false);
        var submission = submissions.findMine(assignmentId, actor.userId());
        if (submission.isEmpty()) {
            return null;
        }
        long id = submission.get().id();
        GradeRow grade = grade(id);
        return grade == null || grade.publishedAtMs() == null ? null
                : new FeedbackVO(id, grade.score(), assignment.maxScore(), grade.comment(),
                        Instant.ofEpochMilli(grade.publishedAtMs()));
    }

    private GradeRow grade(long id) {
        return mapper.findGrade(id).orElse(null);
    }
}
