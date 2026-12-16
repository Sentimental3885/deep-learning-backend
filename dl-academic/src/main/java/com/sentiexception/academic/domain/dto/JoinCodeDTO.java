package com.sentiexception.academic.domain.dto;

import java.time.Instant;

public record JoinCodeDTO(Boolean enabled, Instant expiresAt) {}
