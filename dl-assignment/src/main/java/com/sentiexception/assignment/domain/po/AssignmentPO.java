package com.sentiexception.assignment.domain.po;

import com.sentiexception.assignment.domain.enums.AssignmentType;
import java.math.BigDecimal;

public record AssignmentPO(long id, AssignmentType type, String title, long dueAtMs, BigDecimal maxScore, Long publishedAtMs) {}
