package com.sentiexception.academic.domain.vo;

import java.time.Instant;

public record JoinCodeVO(String joinCode, boolean enabled, Instant expiresAt) {}
