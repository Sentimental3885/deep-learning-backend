package com.sentiexception.academic.domain.dto;

import java.time.LocalDate;

public record TermDTO(String name, LocalDate startDate, LocalDate endDate, Boolean current) {}
