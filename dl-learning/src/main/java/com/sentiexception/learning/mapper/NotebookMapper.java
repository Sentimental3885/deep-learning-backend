package com.sentiexception.learning.mapper;

import com.sentiexception.framework.context.LoginPrincipal;
import com.sentiexception.learning.domain.dto.NotebookDTO;
import com.sentiexception.learning.domain.vo.NotebookVO;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface NotebookMapper {

    Long countNotebooks(@Param("user") long user);

    List<NotebookVO> findNotebooks(
            @Param("user") long user,
            @Param("size") int size,
            @Param("offset") long offset);

    int insertNotebook(@Param("actor") LoginPrincipal actor, @Param("input") NotebookDTO input);

    NotebookVO findNotebook(@Param("actor") LoginPrincipal actor, @Param("input") NotebookDTO input);

    Optional<Long> findNotebookId(@Param("notebookId") long notebookId, @Param("userId") long userId);
}
