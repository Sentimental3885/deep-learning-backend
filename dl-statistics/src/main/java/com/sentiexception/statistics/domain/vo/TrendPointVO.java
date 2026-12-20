package com.sentiexception.statistics.domain.vo;
import java.time.LocalDate;
public record TrendPointVO(LocalDate date, long newUsers, long publishedAssignments, long submissions, long aiTurns) {}
