package com.sentiexception.assignment.domain.query;

import com.sentiexception.assignment.domain.enums.AssignmentType;
import com.sentiexception.assignment.domain.vo.AssignmentVO;
import com.sentiexception.assignment.domain.vo.GroupProgressVO;
import java.math.BigDecimal;
import java.time.Instant;

public record AssignmentDetailRow(
        long id,
        AssignmentType type,
        String title,
        String requirements,
        String submissionInstructions,
        String gradingInstructions,
        long dueAtMs,
        BigDecimal maxScore,
        Long publishedAtMs,
        Long submissionId,
        Long gradePublished,
        Long groupId,
        long taskCount,
        long completedTasks) {
    public AssignmentVO view() {
        boolean feedback = gradePublished != null;
        String state = feedback ? "GRADED" : submissionId != null ? "SUBMITTED" : "NOT_SUBMITTED";
        var progress = groupId == null ? null : new GroupProgressVO(groupId, completedTasks, taskCount);
        return new AssignmentVO(id, type, title, requirements, submissionInstructions, gradingInstructions,
                Instant.ofEpochMilli(dueAtMs), maxScore, publishedAtMs == null ? null : Instant.ofEpochMilli(publishedAtMs),
                state, feedback, progress);
    }
}
