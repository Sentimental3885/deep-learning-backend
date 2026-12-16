package com.sentiexception.academic.domain.dto;

import com.sentiexception.academic.domain.enums.WeekPattern;

public record ScheduleSlotDTO(int dayOfWeek, int startSection, int endSection, int startWeek, int endWeek,
                              WeekPattern weekPattern, String classroom) {}
