package com.sentiexception.learning.domain.dto;

import java.time.LocalDate;

public record PlanDTO(String title, LocalDate date, Integer estimatedMinutes) {}
