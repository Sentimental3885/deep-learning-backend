package com.sentiexception.statistics.domain.vo;
import java.util.List;
public record RequestMetricsVO(long windowStartMs, long windowEndMs, long requestCount, long clientErrorCount, long serverErrorCount, double errorRate, double averageDurationMs, List<RequestMinuteVO> minutes) {}
