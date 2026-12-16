package com.sentiexception.learning.service;

import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.common.result.Page;
import com.sentiexception.framework.context.CurrentUser;
import com.sentiexception.learning.domain.dto.TodoChangeDTO;
import com.sentiexception.learning.domain.dto.TodoDTO;
import com.sentiexception.learning.domain.po.TodoPO;
import com.sentiexception.learning.domain.query.TodoRow;
import com.sentiexception.learning.domain.vo.TodoChangeVO;
import com.sentiexception.learning.domain.vo.TodoPageVO;
import com.sentiexception.learning.domain.vo.TodoVO;
import com.sentiexception.learning.mapper.TodoMapper;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class TodoService {
    private final TodoMapper mapper;

    public TodoPageVO listTodos(int page, int size) {
        long user = CurrentUser.require().userId();
        long offset = Page.offset(page, size);
        var items = items(user, offset, size);
        long total = mapper.countTodos(user);
        return new TodoPageVO(items, total, page, size, incomplete(user));
    }

    public List<TodoVO> items(long user, long offset, int size) {
        return mapper.findTodos(user, size, offset).stream().map(TodoRow::view).toList();
    }

    public long incomplete(long user) {
        return mapper.countIncomplete(user);
    }

    public TodoVO createTodo(TodoDTO request) {
        long user = CurrentUser.require().userId();
        String content = LearningPlanService.checkedText(request.content(), 512);
        long now = System.currentTimeMillis();
        var entity = TodoPO.builder()
                .userId(user)
                .content(content)
                .createdAtMs(now)
                .build();
        mapper.insert(entity);
        long id = entity.getId();
        return new TodoVO(id, content, false, Instant.ofEpochMilli(now));
    }

    @Transactional
    public TodoChangeVO updateTodo(long id, TodoChangeDTO request) {
        if (request.completed() == null) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        long user = CurrentUser.require().userId();
        mapper.updateTodo(id, user, request.completed());
        var todo = mapper.findTodo(user, id).map(TodoRow::view).orElseThrow(() -> new BizException(BizCode.RESOURCE_NOT_FOUND));
        return new TodoChangeVO(todo, incomplete(user));
    }
}
