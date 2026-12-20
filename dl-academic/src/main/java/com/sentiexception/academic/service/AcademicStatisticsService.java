package com.sentiexception.academic.service;
import com.sentiexception.common.domain.query.*;

import com.sentiexception.academic.mapper.AcademicStatisticsMapper;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
@Service
@RequiredArgsConstructor
public class AcademicStatisticsService {
    private final AcademicStatisticsMapper mapper;
    public List<MetricCount> summary(Long schoolId) {
        return mapper.summary(schoolId);
    }
    public List<SchoolMetricCount> schoolMetrics() {
        return mapper.schoolMetrics();
    }
}
