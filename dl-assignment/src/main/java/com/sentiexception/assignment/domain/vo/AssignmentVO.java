package com.sentiexception.assignment.domain.vo;

import com.sentiexception.assignment.domain.enums.AssignmentType;
import java.math.BigDecimal;
import java.time.Instant;

public record AssignmentVO(long id, AssignmentType type, String title, String requirements, String submissionInstructions,
                           String gradingInstructions, Instant dueAt, BigDecimal maxScore, Instant publishedAt,
                           String submissionStatus, boolean feedbackAvailable, GroupProgressVO groupSummary) {}
