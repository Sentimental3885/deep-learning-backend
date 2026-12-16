package com.sentiexception.learning.domain.query;

import com.sentiexception.learning.domain.vo.TodoVO;
import java.time.Instant;

public record TodoRow(long id, String content, boolean completed, long createdAtMs) {
    public TodoVO view() {
        return new TodoVO(id, content, completed, Instant.ofEpochMilli(createdAtMs));
    }
}
