package com.sentiexception.academic;

import com.sentiexception.framework.auth.LoginPrincipal;

public interface OfferingAssignmentCounts {
    long pending(LoginPrincipal student, long offeringId);
}
