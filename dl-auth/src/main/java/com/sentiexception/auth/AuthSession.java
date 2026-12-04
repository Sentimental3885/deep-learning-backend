package com.sentiexception.auth;

import com.sentiexception.common.auth.Role;

import java.time.Instant;

record AuthSession(String id, long userId, long schoolId, Role role, long authVersion,
                   boolean mustChangePassword, Instant expiresAt) {
}
