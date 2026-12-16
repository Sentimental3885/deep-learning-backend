package com.sentiexception.learning.domain.vo;

import java.time.Instant;

public record NoteVO(long id, String title, String content, boolean starred, long version, Instant updatedAt) {}
