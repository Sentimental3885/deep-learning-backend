package com.sentiexception.statistics.domain.vo;

public record OverviewVO(long collectedAtMs, Long schoolId, long schoolCount, long userCount, long courseCount, long offeringCount, long assignmentCount, long submissionCount, long storageBytes) {}
