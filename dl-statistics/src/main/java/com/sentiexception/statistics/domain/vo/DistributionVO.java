package com.sentiexception.statistics.domain.vo;
import java.util.List;
public record DistributionVO(long collectedAtMs, Long schoolId, List<MetricCountVO> userRoles,
                             List<MetricCountVO> accountStatuses, List<MetricCountVO> assignmentTypes,
                             List<MetricCountVO> submissionTypes, List<MetricCountVO> gradingStatuses) {}
