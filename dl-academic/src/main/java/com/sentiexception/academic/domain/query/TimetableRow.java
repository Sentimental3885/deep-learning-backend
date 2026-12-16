package com.sentiexception.academic.domain.query;

import com.sentiexception.academic.domain.enums.WeekPattern;

public record TimetableRow(long offeringId, String courseName, int dayOfWeek, int startSection, int endSection,
                           int startWeek, int endWeek, WeekPattern weekPattern, String classroom) {}
