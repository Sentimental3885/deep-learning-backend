package com.sentiexception.assignment.domain.query;

import com.sentiexception.assignment.domain.vo.FeedbackItemVO;
import java.math.BigDecimal;
import java.time.Instant;

public record FeedbackItemRow(
        long offeringId,
        long assignmentId,
        String title,
        String courseName,
        long submissionId,
        BigDecimal score,
        BigDecimal maxScore,
        String comment,
        long publishedAtMs) {
    public FeedbackItemVO view() {
        return new FeedbackItemVO(offeringId, assignmentId, submissionId, title, courseName,
                score, maxScore, comment, Instant.ofEpochMilli(publishedAtMs));
    }
}
