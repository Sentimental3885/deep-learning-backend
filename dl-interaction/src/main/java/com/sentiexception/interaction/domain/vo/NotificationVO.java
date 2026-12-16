package com.sentiexception.interaction.domain.vo;

import java.time.Instant;

public record NotificationVO(long id, String type, String title, Instant readAt, Instant createdAt, NotificationTargetVO target) {}
