package com.sentiexception.interaction.domain.query;

import com.sentiexception.interaction.domain.vo.PostSummaryVO;
import java.time.Instant;

public record PostSummaryRow(
        long id,
        String title,
        long categoryId,
        String categoryName,
        long authorUserId,
        long createdAtMs) {
    public PostSummaryVO view() {
        return new PostSummaryVO(id, title, categoryId, categoryName, authorUserId, Instant.ofEpochMilli(createdAtMs));
    }
}
