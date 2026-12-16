package com.sentiexception.assignment.domain.query;

import com.sentiexception.assignment.domain.vo.AssignmentItemVO;
import java.time.Instant;

public record AssignmentItemRow(
        long offeringId,
        long assignmentId,
        String title,
        String courseName,
        long dueAtMs,
        String type,
        Long groupId,
        Long submissionId,
        Long gradedSubmissionId) {
    public AssignmentItemVO view() {
        String state = gradedSubmissionId != null ? "GRADED" : submissionId != null ? "SUBMITTED" : "NOT_SUBMITTED";
        return new AssignmentItemVO(offeringId, assignmentId, title, courseName, Instant.ofEpochMilli(dueAtMs), type, groupId, state);
    }
}
