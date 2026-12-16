package com.sentiexception.assignment.domain.dto;

import com.sentiexception.assignment.domain.enums.AssignmentType;
import java.math.BigDecimal;
import java.time.Instant;

public record AssignmentSaveDTO(AssignmentType type, String title, String requirements, String submissionInstructions,
                                String gradingInstructions, Instant dueAt, BigDecimal maxScore) {}
