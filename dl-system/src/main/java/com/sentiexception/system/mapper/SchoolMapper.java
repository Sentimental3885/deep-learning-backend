package com.sentiexception.system.mapper;

import com.sentiexception.common.result.GeneratedKey;
import com.sentiexception.system.domain.vo.SchoolOptionVO;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface SchoolMapper {

    List<SchoolOptionVO> findOptions();

    Long findIdByName(@Param("name") String name);

    int insertSchoolWithKey(@Param("name") String name, @Param("key") GeneratedKey key);

    default long insertSchool(String name) {
        var key = new GeneratedKey();
        insertSchoolWithKey(name, key);
        return key.getId();
    }

    int rename(@Param("schoolId") long schoolId, @Param("name") String name);

    Long lockSchool(@Param("schoolId") long schoolId);
}
