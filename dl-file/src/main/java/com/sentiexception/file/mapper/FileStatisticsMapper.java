package com.sentiexception.file.mapper;
import com.sentiexception.common.domain.query.*;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
@Mapper
public interface FileStatisticsMapper {
    List<MetricCount> summary(@Param("schoolId") Long schoolId);
    List<MetricCount> types(@Param("schoolId") Long schoolId);
}
