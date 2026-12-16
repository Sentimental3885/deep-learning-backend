package com.sentiexception.learning.domain.vo;

import com.sentiexception.learning.domain.enums.SearchType;

public record SearchHitVO(SearchType type, long id, String title, long offeringId, Long assignmentId) {}
