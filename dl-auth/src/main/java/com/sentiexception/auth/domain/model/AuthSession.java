package com.sentiexception.auth.domain.model;

import com.sentiexception.common.auth.Role;
import java.time.Instant;

public record AuthSession(String id, long userId, long schoolId, Role role, long authVersion,
                          boolean mustChangePassword, Instant expiresAt) {
}
