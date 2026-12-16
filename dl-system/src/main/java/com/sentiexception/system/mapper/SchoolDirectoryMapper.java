package com.sentiexception.system.mapper;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.sentiexception.common.result.GeneratedKey;
import com.sentiexception.system.domain.dto.ClassDTO;
import com.sentiexception.system.domain.vo.DirectoryAccountVO;
import com.sentiexception.system.domain.vo.MajorVO;
import com.sentiexception.system.domain.vo.SchoolClassVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface SchoolDirectoryMapper {

    IPage<DirectoryAccountVO> accounts(
            IPage<DirectoryAccountVO> page,
            @Param("schoolId") long schoolId,
            @Param("role") Integer role,
            @Param("status") Integer status,
            @Param("keyword") String keyword);

    IPage<MajorVO> majors(IPage<MajorVO> page, @Param("schoolId") long schoolId);

    IPage<SchoolClassVO> classes(
            IPage<SchoolClassVO> page,
            @Param("schoolId") long schoolId,
            @Param("majorId") Long majorId);

    boolean majorExists(@Param("schoolId") long schoolId, @Param("id") long id);

    boolean classExists(@Param("schoolId") long schoolId, @Param("id") long id);

    boolean schoolExists(@Param("schoolId") long schoolId);

    int insertMajorWithKey(
            @Param("schoolId") long schoolId,
            @Param("name") String name,
            @Param("key") GeneratedKey key);

    default long insertMajor(long schoolId, String name) {
        var key = new GeneratedKey();
        insertMajorWithKey(schoolId, name, key);
        return key.getId();
    }

    int updateMajor(@Param("schoolId") long schoolId, @Param("id") Long id, @Param("name") String name);

    int insertClassWithKey(
            @Param("schoolId") long schoolId,
            @Param("input") ClassDTO input,
            @Param("name") String name,
            @Param("key") GeneratedKey key);

    default long insertClass(long schoolId, ClassDTO input, String name) {
        var key = new GeneratedKey();
        insertClassWithKey(schoolId, input, name, key);
        return key.getId();
    }

    int updateClass(
            @Param("schoolId") long schoolId,
            @Param("id") Long id,
            @Param("input") ClassDTO input,
            @Param("name") String name);
}
