package com.sentiexception.academic.domain.vo;

import java.time.LocalDate;
import java.util.List;

public record TimetableDayVO(LocalDate date, List<ClassEntryVO> classes) {}
