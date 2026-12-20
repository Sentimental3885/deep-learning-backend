package com.sentiexception.statistics.domain.vo;

public record RuntimeVO(long collectedAtMs, long startedAtMs, long uptimeMs, long heapUsedBytes, long heapCommittedBytes, long heapMaxBytes, Double processCpuUsage, DependencyStatusVO mysql, DependencyStatusVO redis, RequestMetricsVO requests) {}
