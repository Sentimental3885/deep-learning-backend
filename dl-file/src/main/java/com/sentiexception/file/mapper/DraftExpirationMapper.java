package com.sentiexception.file.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface DraftExpirationMapper {

    int expire(@Param("lifetimeHours") int lifetimeHours);
}
