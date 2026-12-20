package com.sentiexception.file.service;
import com.sentiexception.common.domain.query.*;

import com.sentiexception.file.mapper.FileStatisticsMapper;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
@Service
@RequiredArgsConstructor
public class FileStatisticsService {
    private final FileStatisticsMapper mapper;
    public List<MetricCount> summary(Long schoolId) {
        return mapper.summary(schoolId);
    }
    public List<MetricCount> types(Long schoolId) {
        return mapper.types(schoolId);
    }
}
