package com.sentiexception.assignment.domain.vo;

import java.time.Instant;

public record AssignmentItemVO(long offeringId, long assignmentId, String title, String courseName,
                               Instant dueAt, String type, Long groupId, String submissionStatus) {}
