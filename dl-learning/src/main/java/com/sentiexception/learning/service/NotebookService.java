package com.sentiexception.learning.service;

import com.sentiexception.academic.service.OfferingAccessService;
import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.common.result.Page;
import com.sentiexception.framework.context.CurrentUser;
import com.sentiexception.learning.domain.dto.NotebookDTO;
import com.sentiexception.learning.domain.vo.NotebookVO;
import com.sentiexception.learning.mapper.NotebookMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class NotebookService {
    private final NotebookMapper mapper;
    private final OfferingAccessService access;

    public Page<NotebookVO> notebooks(int page, int size) {
        long offset = Page.offset(page, size);
        long user = CurrentUser.require().userId();
        long total = mapper.countNotebooks(user);
        var items = mapper.findNotebooks(user, size, offset);
        return new Page<>(items, total, page, size);
    }

    @Transactional
    public NotebookVO createNotebook(NotebookDTO input) {
        var actor = CurrentUser.require();
        access.requireMember(actor, input.offeringId());
        mapper.insertNotebook(actor, input);
        return mapper.findNotebook(actor, input);
    }

    void requireNotebook(long notebookId) {
        mapper.findNotebookId(notebookId, CurrentUser.require().userId())
                .orElseThrow(() -> new BizException(BizCode.RESOURCE_NOT_FOUND));
    }
}
