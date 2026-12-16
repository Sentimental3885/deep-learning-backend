package com.sentiexception.learning.domain.vo;

import java.time.LocalDate;

public record PlanVO(long id, String title, LocalDate date, int estimatedMinutes) {}
