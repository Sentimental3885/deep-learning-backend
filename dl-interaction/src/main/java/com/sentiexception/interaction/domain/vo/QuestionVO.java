package com.sentiexception.interaction.domain.vo;

import com.sentiexception.interaction.domain.enums.QuestionStatus;
import java.time.Instant;

public record QuestionVO(long id, String title, String description, String authorName, QuestionStatus status, ReplyVO reply, Instant createdAt) {}
