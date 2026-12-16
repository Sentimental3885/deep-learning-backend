package com.sentiexception.assignment.domain.query;

public record SubmissionRow(
        long id,
        long assignmentId,
        long userId,
        Long groupId,
        String requestId,
        String description,
        long submittedMs) {}
