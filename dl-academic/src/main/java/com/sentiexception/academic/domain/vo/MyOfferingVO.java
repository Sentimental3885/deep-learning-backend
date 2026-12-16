package com.sentiexception.academic.domain.vo;

public record MyOfferingVO(long id, String courseName, long termId, String termName,
                           java.util.List<TeacherVO> teachers, Long pendingAssignmentCount) {}
