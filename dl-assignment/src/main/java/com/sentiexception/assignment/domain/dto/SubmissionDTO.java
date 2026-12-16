package com.sentiexception.assignment.domain.dto;

import java.util.List;
import java.util.UUID;

public record SubmissionDTO(UUID clientRequestId, String description, List<Long> uploadIds) {}
