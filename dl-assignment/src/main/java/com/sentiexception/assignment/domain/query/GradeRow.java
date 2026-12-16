package com.sentiexception.assignment.domain.query;

import java.math.BigDecimal;

public record GradeRow(BigDecimal score, String comment, Long publishedAtMs) {}
