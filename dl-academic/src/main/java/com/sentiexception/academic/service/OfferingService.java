package com.sentiexception.academic.service;

import com.sentiexception.academic.domain.dto.OfferingDTO;
import com.sentiexception.academic.domain.dto.TeachersDTO;
import com.sentiexception.academic.domain.po.OfferingPO;
import com.sentiexception.academic.domain.vo.OfferingDetailsVO;
import com.sentiexception.academic.mapper.OfferingMapper;
import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.common.result.Page;
import com.sentiexception.framework.context.CurrentUser;
import java.util.HashSet;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class OfferingService {
    private final OfferingMapper mapper;
    private final OfferingAccessService access;

    public Page<OfferingDetailsVO> offerings(Long termId, int page, int size) {
        long offset = Page.offset(page, size);
        long school = school();
        long count = mapper.countOfferings(school, termId);
        var items = mapper.findOfferingIds(school, termId, size, offset).stream().map(this::details).toList();
        return new Page<>(items, count, page, size);
    }

    @Transactional
    public OfferingDetailsVO createOffering(OfferingDTO input) {
        requireTerm(input.termId());
        requireCourse(input.courseId());
        var entity = OfferingPO.builder()
                .termId(input.termId())
                .courseId(input.courseId())
                .build();
        mapper.insert(entity);
        long id = entity.getId();
        replaceTeachers(id, school(), input.teacherIds());
        return details(id);
    }

    @Transactional
    public OfferingDetailsVO updateTeachers(long offeringId, TeachersDTO input) {
        var offering = access.requireSchool(CurrentUser.require(), offeringId, true);
        replaceTeachers(offeringId, offering.schoolId(), input.teacherIds());
        return details(offeringId);
    }

    public OfferingDetailsVO offering(long offeringId) {
        return details(offeringId);
    }

    public OfferingDetailsVO details(long id) {
        var offering = access.requireMember(CurrentUser.require(), id);
        var teachers = mapper.findTeachers(id);
        return new OfferingDetailsVO(id, offering.courseId(), offering.courseName(), offering.termId(),
                offering.termName(), teachers);
    }

    private void replaceTeachers(long offeringId, long school, List<Long> teachers) {
        if (teachers == null || teachers.isEmpty() || teachers.size() > 50 || teachers.contains(null)
                || new HashSet<>(teachers).size() != teachers.size()) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        long active = mapper.countActiveTeachers(teachers, school);
        if (active != teachers.size()) {
            throw new BizException(BizCode.INVALID_REQUEST, "授课教师必须为本校正常账号");
        }
        mapper.deleteTeachers(offeringId);
        for (long teacher : teachers) {
            mapper.insertTeacher(offeringId, teacher);
        }
    }

    void requireTerm(long id) {
        mapper.findTerm(id, school())
                .orElseThrow(() -> new BizException(BizCode.RESOURCE_NOT_FOUND));
    }

    void requireCourse(long id) {
        mapper.findCourse(id, school())
                .orElseThrow(() -> new BizException(BizCode.RESOURCE_NOT_FOUND));
    }

    static String required(String text, int maxLength) {
        if (text == null || text.isBlank() || text.length() > maxLength) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        return text.strip();
    }

    private static long school() {
        return CurrentUser.require().schoolId();
    }
}
