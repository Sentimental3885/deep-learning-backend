package com.sentiexception.assignment.domain.dto;

import java.util.List;
import java.util.UUID;

public record GroupSubmissionDTO(UUID clientRequestId, String description, List<Long> uploadIds, List<Long> artifactIds) {}
