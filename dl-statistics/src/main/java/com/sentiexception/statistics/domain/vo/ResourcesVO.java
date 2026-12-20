package com.sentiexception.statistics.domain.vo;
import java.util.List;
public record ResourcesVO(long collectedAtMs, Long schoolId, long uploadCount, long assetCount, long storageBytes,
                          List<MetricCountVO> fileTypes, long aiTurnCount, List<MetricCountVO> aiStatuses) {}
