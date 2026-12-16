package com.sentiexception.academic.domain.query;

public record JoinTarget(long id, long termId, boolean enabled, Long expiresMs) {}
