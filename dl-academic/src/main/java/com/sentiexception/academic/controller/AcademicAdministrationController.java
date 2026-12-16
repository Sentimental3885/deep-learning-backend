package com.sentiexception.academic.controller;

import com.sentiexception.academic.domain.dto.CourseDTO;
import com.sentiexception.academic.domain.dto.OfferingDTO;
import com.sentiexception.academic.domain.dto.TeachersDTO;
import com.sentiexception.academic.domain.dto.TermDTO;
import com.sentiexception.academic.domain.vo.CourseVO;
import com.sentiexception.academic.domain.vo.OfferingDetailsVO;
import com.sentiexception.academic.domain.vo.TermVO;
import com.sentiexception.academic.service.CourseService;
import com.sentiexception.academic.service.OfferingService;
import com.sentiexception.academic.service.TermService;
import com.sentiexception.common.auth.Role;
import com.sentiexception.common.result.Page;
import com.sentiexception.common.result.Result;
import com.sentiexception.framework.annotation.RequireRole;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/academic")
@RequiredArgsConstructor
public class AcademicAdministrationController {
    private final OfferingService service;
    private final TermService terms;
    private final CourseService courses;

    @GetMapping("/terms")
    public Result<List<TermVO>> terms() {
        return Result.success(terms.terms());
    }

    @RequireRole({Role.SCHOOL_ADMIN, Role.SUPER_ADMIN})
    @PostMapping("/terms")
    public Result<TermVO> createTerm(@RequestBody TermDTO input) {
        return Result.success(terms.createTerm(input));
    }

    @RequireRole({Role.SCHOOL_ADMIN, Role.SUPER_ADMIN})
    @PutMapping("/terms/{termId}")
    public Result<TermVO> updateTerm(@PathVariable long termId, @RequestBody TermDTO input) {
        return Result.success(terms.updateTerm(termId, input));
    }

    @RequireRole({Role.SCHOOL_ADMIN, Role.SUPER_ADMIN})
    @GetMapping("/courses")
    public Result<Page<CourseVO>> courses(@RequestParam(defaultValue = "") String keyword,
                                          @RequestParam(defaultValue = "1") int page,
                                          @RequestParam(defaultValue = "20") int size) {
        return Result.success(courses.courses(keyword, page, size));
    }

    @RequireRole({Role.SCHOOL_ADMIN, Role.SUPER_ADMIN})
    @PostMapping("/courses")
    public Result<CourseVO> createCourse(@RequestBody CourseDTO input) {
        return Result.success(courses.createCourse(input));
    }

    @RequireRole({Role.SCHOOL_ADMIN, Role.SUPER_ADMIN})
    @PutMapping("/courses/{courseId}")
    public Result<CourseVO> updateCourse(@PathVariable long courseId, @RequestBody CourseDTO input) {
        return Result.success(courses.updateCourse(courseId, input));
    }

    @RequireRole({Role.SCHOOL_ADMIN, Role.SUPER_ADMIN})
    @GetMapping("/offerings")
    public Result<Page<OfferingDetailsVO>> offerings(@RequestParam(required = false) Long termId,
                                                     @RequestParam(defaultValue = "1") int page,
                                                     @RequestParam(defaultValue = "20") int size) {
        return Result.success(service.offerings(termId, page, size));
    }

    @RequireRole({Role.SCHOOL_ADMIN, Role.SUPER_ADMIN})
    @PostMapping("/offerings")
    public Result<OfferingDetailsVO> createOffering(@RequestBody OfferingDTO input) {
        return Result.success(service.createOffering(input));
    }

    @RequireRole({Role.SCHOOL_ADMIN, Role.SUPER_ADMIN})
    @PatchMapping("/offerings/{offeringId}")
    public Result<OfferingDetailsVO> updateTeachers(@PathVariable long offeringId, @RequestBody TeachersDTO input) {
        return Result.success(service.updateTeachers(offeringId, input));
    }

    @GetMapping("/offerings/{offeringId}")
    public Result<OfferingDetailsVO> offering(@PathVariable long offeringId) {
        return Result.success(service.offering(offeringId));
    }
}
