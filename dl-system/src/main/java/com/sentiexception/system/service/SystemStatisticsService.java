package com.sentiexception.system.service;
import com.sentiexception.common.domain.query.*;
import com.sentiexception.system.domain.vo.SchoolOptionVO;
import com.sentiexception.system.mapper.SystemStatisticsMapper;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
@Service
@RequiredArgsConstructor
public class SystemStatisticsService {
    private final SystemStatisticsMapper mapper;
    public List<MetricCount> summary(Long schoolId) {
        return mapper.summary(schoolId);
    }
    public List<SchoolOptionVO> schools() {
        return mapper.schools();
    }
    public boolean schoolExists(long schoolId) {
        return mapper.schoolExists(schoolId);
    }
    public List<SchoolMetricCount> schoolMetrics() {
        return mapper.schoolMetrics();
    }
    public List<DayMetricCount> trends(Long schoolId, LocalDateTime start, LocalDateTime end) {
        return mapper.trends(schoolId, start, end);
    }
}
