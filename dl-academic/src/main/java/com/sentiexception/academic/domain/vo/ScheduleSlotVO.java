package com.sentiexception.academic.domain.vo;

import com.sentiexception.academic.domain.enums.WeekPattern;

public record ScheduleSlotVO(int dayOfWeek, int startSection, int endSection, int startWeek, int endWeek,
                             WeekPattern weekPattern, String classroom) {}
