package com.sentiexception.academic.domain.dto;

import com.sentiexception.academic.domain.enums.MaterialType;
import java.util.List;

public record MaterialDTO(MaterialType type, String title, String description, Integer teachingWeek, List<Long> uploadIds,
                          Integer questionCount, List<String> knowledgePoints) {}
