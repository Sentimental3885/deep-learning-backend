package com.sentiexception.assignment.service;
import com.sentiexception.common.domain.query.*;

import com.sentiexception.assignment.mapper.AssignmentStatisticsMapper;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
@Service
@RequiredArgsConstructor
public class AssignmentStatisticsService {
    private final AssignmentStatisticsMapper mapper;
    public List<MetricCount> summary(Long schoolId) {
        return mapper.summary(schoolId);
    }
    public List<DayMetricCount> trends(Long schoolId, long fromMs, long toMs) {
        return mapper.trends(schoolId, fromMs, toMs);
    }
    public List<SchoolMetricCount> schoolMetrics() {
        return mapper.schoolMetrics();
    }
}
