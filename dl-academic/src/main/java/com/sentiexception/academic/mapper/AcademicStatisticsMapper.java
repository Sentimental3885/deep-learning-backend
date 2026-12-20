package com.sentiexception.academic.mapper;
import com.sentiexception.common.domain.query.*;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
@Mapper
public interface AcademicStatisticsMapper {
    List<MetricCount> summary(@Param("schoolId") Long schoolId);
    List<SchoolMetricCount> schoolMetrics();
}
