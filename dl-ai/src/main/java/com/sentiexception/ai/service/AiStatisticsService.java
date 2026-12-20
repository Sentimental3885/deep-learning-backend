package com.sentiexception.ai.service;
import com.sentiexception.common.domain.query.*;

import com.sentiexception.ai.mapper.AiStatisticsMapper;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
@Service
@RequiredArgsConstructor
public class AiStatisticsService {
    private final AiStatisticsMapper mapper;
    public List<MetricCount> summary(Long schoolId) {
        return mapper.summary(schoolId);
    }
    public List<DayMetricCount> trends(Long schoolId, long fromMs, long toMs) {
        return mapper.trends(schoolId, fromMs, toMs);
    }
}
