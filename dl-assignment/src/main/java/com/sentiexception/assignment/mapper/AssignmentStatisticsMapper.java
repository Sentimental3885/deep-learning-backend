package com.sentiexception.assignment.mapper;
import com.sentiexception.common.domain.query.*;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
@Mapper
public interface AssignmentStatisticsMapper {
    List<MetricCount> summary(@Param("schoolId") Long schoolId);
    List<DayMetricCount> trends(@Param("schoolId") Long schoolId, @Param("fromMs") long fromMs, @Param("toMs") long toMs);
    List<SchoolMetricCount> schoolMetrics();
}
