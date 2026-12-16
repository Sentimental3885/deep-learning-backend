package com.sentiexception.ai.domain.query;

import com.sentiexception.ai.domain.enums.MessageStatus;
import com.sentiexception.ai.domain.vo.TurnVO;
import java.time.Instant;

public record TurnRow(
        long id,
        String clientRequestId,
        String question,
        String answer,
        String model,
        long createdAtMs,
        long updatedAtMs,
        MessageStatus status) {
    public TurnVO view() {
        return new TurnVO(id, clientRequestId, question, answer, model, status, Instant.ofEpochMilli(createdAtMs), Instant.ofEpochMilli(updatedAtMs));
    }
}
