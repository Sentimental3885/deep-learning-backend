package com.sentiexception.framework.context;

import com.sentiexception.common.auth.Role;

public record LoginPrincipal(long userId, long schoolId, Role role, String sessionId, long authVersion,
                             boolean mustChangePassword) {
}
