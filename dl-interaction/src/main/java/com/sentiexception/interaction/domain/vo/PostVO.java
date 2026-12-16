package com.sentiexception.interaction.domain.vo;

import java.time.Instant;

public record PostVO(long id, String title, String content, long categoryId, String categoryName, long authorUserId,
                     Instant createdAt) {}
