package com.sentiexception.learning.domain.vo;

import java.time.Instant;

public record TodoVO(long id, String content, boolean completed, Instant createdAt) {}
