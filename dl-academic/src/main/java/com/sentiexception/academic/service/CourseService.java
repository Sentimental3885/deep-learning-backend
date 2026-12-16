package com.sentiexception.academic.service;

import com.sentiexception.academic.domain.dto.CourseDTO;
import com.sentiexception.academic.domain.po.CoursePO;
import com.sentiexception.academic.domain.vo.CourseVO;
import com.sentiexception.academic.mapper.CourseMapper;
import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.common.result.Page;
import com.sentiexception.framework.context.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CourseService {
    private final CourseMapper mapper;
    private final OfferingService offerings;

    public Page<CourseVO> courses(String keyword, int page, int size) {
        Page.offset(page, size);
        long school = CurrentUser.require().schoolId();
        String match = "%" + keyword.strip() + "%";
        var result = mapper.findCourses(new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(page, size),
                school, match);
        return new Page<>(result.getRecords(), result.getTotal(), page, size);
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
            offerings.requireCourse(id);
        }
        try {
            if (id == null) {
                var entity = CoursePO.builder()
                        .code(code)
                        .name(name)
                        .description(description)
                        .schoolId(CurrentUser.require().schoolId())
                        .build();
                mapper.insert(entity);
                id = entity.getId();
            } else {
                mapper.updateCourse(id, code, name, description, CurrentUser.require().schoolId());
            }
        } catch (DuplicateKeyException duplicate) {
            throw new BizException(BizCode.BUSINESS_CONFLICT, "课程编号已存在");
        }
        return new CourseVO(id, code, name, description);
    }
}
