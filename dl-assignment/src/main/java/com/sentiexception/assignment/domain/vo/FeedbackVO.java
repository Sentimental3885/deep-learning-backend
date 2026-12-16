package com.sentiexception.assignment.domain.vo;

import java.math.BigDecimal;
import java.time.Instant;

public record FeedbackVO(long submissionId, BigDecimal score, BigDecimal maxScore, String comment, Instant publishedAt) {}
