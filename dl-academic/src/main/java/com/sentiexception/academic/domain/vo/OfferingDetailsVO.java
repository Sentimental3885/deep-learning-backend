package com.sentiexception.academic.domain.vo;

import java.util.List;

public record OfferingDetailsVO(long id, long courseId, String courseName, long termId, String termName,
                                List<TeacherVO> teachers) {}
