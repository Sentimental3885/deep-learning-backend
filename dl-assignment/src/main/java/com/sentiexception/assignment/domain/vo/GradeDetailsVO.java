package com.sentiexception.assignment.domain.vo;

import java.math.BigDecimal;
import java.time.Instant;

public record GradeDetailsVO(BigDecimal score, String comment, Instant publishedAt) {}
