package com.sentiexception.statistics.domain.vo;

public record RequestMinuteVO(long minuteStartMs, long requestCount, long clientErrorCount, long serverErrorCount, double averageDurationMs) {}
