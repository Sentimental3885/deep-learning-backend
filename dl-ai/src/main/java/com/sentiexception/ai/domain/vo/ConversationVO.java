package com.sentiexception.ai.domain.vo;

import java.time.Instant;

public record ConversationVO(long id, String title, Instant createdAt, Instant updatedAt) {
}
