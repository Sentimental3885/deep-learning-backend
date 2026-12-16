package com.sentiexception.interaction.domain.query;

import com.sentiexception.interaction.domain.enums.QuestionStatus;
import com.sentiexception.interaction.domain.vo.QuestionVO;
import com.sentiexception.interaction.domain.vo.ReplyVO;
import java.time.Instant;

public record QuestionRow(long id, String title, String description, String reply, Long repliedBy, long userId,
                          String authorName, long createdAtMs, Long repliedAtMs) {
    public QuestionVO view() {
        ReplyVO answer = repliedAtMs == null ? null : new ReplyVO(reply, repliedBy, Instant.ofEpochMilli(repliedAtMs));
        return new QuestionVO(id, title, description, authorName, answer == null ? QuestionStatus.PENDING : QuestionStatus.ANSWERED,
                answer, Instant.ofEpochMilli(createdAtMs));
    }
}
