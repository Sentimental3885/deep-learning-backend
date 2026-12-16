package com.sentiexception.assignment.domain.vo;

import java.time.Instant;

public record FeedbackItemVO(long offeringId, long assignmentId, long submissionId, String title, String courseName,
                             java.math.BigDecimal score, java.math.BigDecimal maxScore, String comment, Instant publishedAt) {}
