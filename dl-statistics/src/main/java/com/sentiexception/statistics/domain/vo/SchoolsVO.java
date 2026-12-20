package com.sentiexception.statistics.domain.vo;
import com.sentiexception.common.result.Page;
public record SchoolsVO(long collectedAtMs, String sortBy, Page<SchoolStatisticsVO> schools) {}
