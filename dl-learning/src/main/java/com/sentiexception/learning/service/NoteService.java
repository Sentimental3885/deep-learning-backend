package com.sentiexception.learning.service;

import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.common.result.Page;
import com.sentiexception.learning.domain.dto.NoteDTO;
import com.sentiexception.learning.domain.po.NotePO;
import com.sentiexception.learning.domain.query.NoteRow;
import com.sentiexception.learning.domain.vo.NoteVO;
import com.sentiexception.learning.mapper.NoteMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class NoteService {
    private final NoteMapper mapper;
    private final NotebookService notebooks;

    public Page<NoteVO> notes(long notebookId, int page, int size) {
        notebooks.requireNotebook(notebookId);
        long offset = Page.offset(page, size);
        long count = mapper.countNotes(notebookId);
        var items = mapper.findNotes(notebookId, size, offset).stream().map(NoteRow::view).toList();
        return new Page<>(items, count, page, size);
    }

    public NoteVO createNote(long notebookId, NoteDTO input) {
        notebooks.requireNotebook(notebookId);
        long now = System.currentTimeMillis();
        var entity = NotePO.builder()
                .notebookId(notebookId)
                .title(validate(input))
                .content(input.content())
                .updatedAtMs(now)
                .build();
        mapper.insert(entity);
        long id = entity.getId();
        return note(notebookId, id);
    }

    public NoteVO getNote(long notebookId, long noteId) {
        notebooks.requireNotebook(notebookId);
        return note(notebookId, noteId);
    }

    @Transactional
    public NoteVO saveNote(long notebookId, long noteId, NoteDTO input) {
        notebooks.requireNotebook(notebookId);
        if (input.version() == null || input.version() < 1 || input.starred() == null) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        int changed = mapper.updateNote(notebookId, input, noteId, validate(input), System.currentTimeMillis());
        NoteVO saved = note(notebookId, noteId);
        if (changed == 0) {
            throw new BizException(BizCode.BUSINESS_CONFLICT, "笔记版本已更新，请重新读取");
        }
        return saved;
    }

    private NoteVO note(long notebookId, long noteId) {
        return mapper.findNote(notebookId, noteId).map(NoteRow::view)
                .orElseThrow(() -> new BizException(BizCode.RESOURCE_NOT_FOUND));
    }

    private static String validate(NoteDTO input) {
        if (input.content() == null || input.content().length() > 200000) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        return LearningPlanService.checkedText(input.title(), 128);
    }
}
