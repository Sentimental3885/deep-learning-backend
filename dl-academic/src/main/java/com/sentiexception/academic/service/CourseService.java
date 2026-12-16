package com.sentiexception.academic.service;

import com.sentiexception.academic.domain.dto.CourseDTO;
import com.sentiexception.academic.domain.vo.CourseVO;
import com.sentiexception.academic.mapper.CourseMapper;
import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.common.result.Page;
import com.sentiexception.framework.auth.CurrentUser;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CourseService {
    private final CourseMapper mapper;
    private final OfferingService offerings;

    public Page<CourseVO> courses(String keyword, int page, int size) {
        long offset = Page.offset(page, size);
        long school = CurrentUser.require().schoolId();
        String match = "%" + keyword.strip() + "%";
        long count = mapper.countCourses(school, match);
        List<CourseVO> items = mapper.findCourses(school, match, size, offset);
        return new Page<>(items, count, page, size);
    }

    public CourseVO createCourse(CourseDTO input) {
        return saveCourse(null, input);
    }

    public CourseVO updateCourse(long courseId, CourseDTO input) {
        return saveCourse(courseId, input);
    }

    private CourseVO saveCourse(Long id, CourseDTO input) {
        String name = OfferingService.required(input.name(), 128);
        String code = OfferingService.required(input.code(), 64);
        String description = input.description();
        if (description != null && description.length() > 8000) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        if (id != null) {
            offerings.requireReference("academic_course", id);
        }
        try {
            id = mapper.saveCourse(id, code, name, description, CurrentUser.require().schoolId());
        } catch (DuplicateKeyException duplicate) {
            throw new BizException(BizCode.BUSINESS_CONFLICT, "课程编号已存在");
        }
        return new CourseVO(id, code, name, description);
    }
}
