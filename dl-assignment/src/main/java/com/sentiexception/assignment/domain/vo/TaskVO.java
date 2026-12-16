package com.sentiexception.assignment.domain.vo;

import com.sentiexception.assignment.domain.enums.GroupTaskStatus;

public record TaskVO(long id, String title, long assigneeUserId, GroupTaskStatus status) {}
