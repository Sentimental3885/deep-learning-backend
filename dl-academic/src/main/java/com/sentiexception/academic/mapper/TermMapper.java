package com.sentiexception.academic.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.sentiexception.academic.domain.dto.TermDTO;
import com.sentiexception.academic.domain.po.TermPO;
import com.sentiexception.academic.domain.vo.TermVO;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface TermMapper extends BaseMapper<TermPO> {

    List<TermVO> findTerms(@Param("schoolId") long schoolId);

    Optional<Long> lockSchool(@Param("school") long school);

    int clearCurrentTerm(@Param("school") long school);

    int updateTerm(
            @Param("id") Long id,
            @Param("name") String name,
            @Param("input") TermDTO input,
            @Param("school") long school);
}
