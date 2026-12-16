package com.sentiexception.academic.domain.vo;

import java.time.Instant;

public record EnrollmentVO(long offeringId, long termId, Instant enrolledAt, boolean alreadyEnrolled) {}
