package com.sentiexception.assignment.domain.query;

import com.sentiexception.assignment.domain.enums.AssignmentType;
import java.math.BigDecimal;

public record AssignmentRow(
        long id,
        AssignmentType type,
        String title,
        long dueAtMs,
        BigDecimal maxScore,
        Long publishedAtMs) {}
