package com.sentiexception.academic.domain.vo;

import java.time.LocalDate;
import java.util.List;

public record TimetableVO(long termId, LocalDate weekStart, List<TimetableDayVO> days) {}
