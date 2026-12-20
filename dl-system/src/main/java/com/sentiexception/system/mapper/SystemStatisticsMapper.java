package com.sentiexception.system.mapper;
import com.sentiexception.common.domain.query.*;
import com.sentiexception.system.domain.vo.SchoolOptionVO;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
@Mapper
public interface SystemStatisticsMapper {
    List<MetricCount> summary(@Param("schoolId") Long schoolId);
    List<SchoolOptionVO> schools();
    boolean schoolExists(@Param("schoolId") long schoolId);
    List<SchoolMetricCount> schoolMetrics();
    List<DayMetricCount> trends(@Param("schoolId") Long schoolId, @Param("start") LocalDateTime start, @Param("end") LocalDateTime end);
}
