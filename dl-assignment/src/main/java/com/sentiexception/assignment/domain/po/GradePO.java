package com.sentiexception.assignment.domain.po;

import java.math.BigDecimal;

public record GradePO(BigDecimal score, String comment, Long publishedAtMs) {}
