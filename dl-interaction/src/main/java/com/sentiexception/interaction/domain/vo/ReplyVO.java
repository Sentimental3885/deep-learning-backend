package com.sentiexception.interaction.domain.vo;

import java.time.Instant;

public record ReplyVO(String content, long teacherUserId, Instant repliedAt) {}
