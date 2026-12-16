package com.sentiexception.ai.domain.query;

import com.sentiexception.ai.domain.vo.ConversationVO;
import java.time.Instant;

public record ConversationRow(long id, String title, long createdAtMs, long updatedAtMs) {
    public ConversationVO view() {
        return new ConversationVO(id, title, Instant.ofEpochMilli(createdAtMs), Instant.ofEpochMilli(updatedAtMs));
    }
}
