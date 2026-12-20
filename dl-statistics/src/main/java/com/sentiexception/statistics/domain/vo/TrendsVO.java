package com.sentiexception.statistics.domain.vo;
import java.time.LocalDate;
import java.util.List;
public record TrendsVO(long collectedAtMs, Long schoolId, String timezone, LocalDate startDate, LocalDate endDate, List<TrendPointVO> points) {}
