package com.sentiexception.interaction.domain.query;

import com.sentiexception.interaction.domain.vo.PostVO;
import java.time.Instant;

public record PostRow(
        long id,
        String title,
        long categoryId,
        String categoryName,
        long authorUserId,
        long createdAtMs,
        String content) {
    public PostVO view() {
        return new PostVO(id, title, content, categoryId, categoryName, authorUserId, Instant.ofEpochMilli(createdAtMs));
    }
}
