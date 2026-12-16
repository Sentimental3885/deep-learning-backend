package com.sentiexception.academic.domain.dto;

import java.util.List;

public record OfferingDTO(long termId, long courseId, List<Long> teacherIds) {}
