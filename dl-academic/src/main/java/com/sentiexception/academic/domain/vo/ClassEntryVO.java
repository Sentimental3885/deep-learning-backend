package com.sentiexception.academic.domain.vo;

import java.time.LocalTime;

public record ClassEntryVO(long offeringId, String courseName, String classroom, int startSection, int endSection,
                           LocalTime startTime, LocalTime endTime) {}
