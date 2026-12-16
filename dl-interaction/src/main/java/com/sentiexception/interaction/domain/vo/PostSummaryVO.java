package com.sentiexception.interaction.domain.vo;

import java.time.Instant;

public record PostSummaryVO(long id, String title, long categoryId, String categoryName, long authorUserId, Instant createdAt) {}
