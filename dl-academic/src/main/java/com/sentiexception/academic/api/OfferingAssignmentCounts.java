package com.sentiexception.academic.api;

import com.sentiexception.framework.context.LoginPrincipal;

public interface OfferingAssignmentCounts {
    long pending(LoginPrincipal student, long offeringId);
}
