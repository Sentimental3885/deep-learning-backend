package com.sentiexception.academic.domain.query;

import com.sentiexception.academic.domain.enums.MaterialType;

public record MaterialRow(long id, long offeringId, MaterialType type, String title, String description,
                          Integer teachingWeek, Integer questionCount, String knowledgePointsJson, boolean published) {}
