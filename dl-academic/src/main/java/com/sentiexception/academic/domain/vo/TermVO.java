package com.sentiexception.academic.domain.vo;

import java.time.LocalDate;

public record TermVO(long id, String name, LocalDate startDate, LocalDate endDate, boolean current) {}
