package com.sentiexception.ai.domain.vo;

import com.sentiexception.ai.domain.enums.MessageStatus;
import java.time.Instant;

public record TurnVO(long id, String clientRequestId, String question, String answer, String model,
                     MessageStatus status, Instant createdAt, Instant updatedAt) {
}
