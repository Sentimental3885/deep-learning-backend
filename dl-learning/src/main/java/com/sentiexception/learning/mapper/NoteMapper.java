package com.sentiexception.learning.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.sentiexception.learning.domain.dto.NoteDTO;
import com.sentiexception.learning.domain.po.NotePO;
import com.sentiexception.learning.domain.query.NoteRow;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface NoteMapper extends BaseMapper<NotePO> {

    Long countNotes(@Param("notebookId") long notebookId);

    List<NoteRow> findNotes(
            @Param("notebookId") long notebookId,
            @Param("size") int size,
            @Param("offset") long offset);

    int updateNote(
            @Param("notebookId") long notebookId,
            @Param("input") NoteDTO input,
            @Param("noteId") long noteId,
            @Param("title") String title,
            @Param("now") long now);

    Optional<NoteRow> findNote(@Param("notebookId") long notebookId, @Param("noteId") long noteId);
}
