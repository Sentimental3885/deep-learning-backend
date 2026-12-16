package com.sentiexception.learning.mapper;

import com.sentiexception.framework.context.LoginPrincipal;
import com.sentiexception.learning.domain.enums.SearchType;
import com.sentiexception.learning.domain.vo.SearchHitVO;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface LearningSearchMapper {

    Long countHits(
            @Param("type") SearchType type,
            @Param("actor") LoginPrincipal actor,
            @Param("keyword") String keyword);

    List<SearchHitVO> findHits(
            @Param("type") SearchType type,
            @Param("actor") LoginPrincipal actor,
            @Param("keyword") String keyword,
            @Param("size") int size,
            @Param("offset") long offset);
}
