package com.sentiexception.academic.controller;

import com.sentiexception.academic.domain.dto.EnrollDTO;
import com.sentiexception.academic.domain.dto.JoinCodeDTO;
import com.sentiexception.academic.domain.vo.EnrolledStudentVO;
import com.sentiexception.academic.domain.vo.EnrollmentVO;
import com.sentiexception.academic.domain.vo.JoinCodeVO;
import com.sentiexception.academic.domain.vo.MyOfferingVO;
import com.sentiexception.academic.service.EnrollmentService;
import com.sentiexception.common.auth.Role;
import com.sentiexception.common.result.Page;
import com.sentiexception.common.result.Result;
import com.sentiexception.framework.annotation.RequireRole;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/academic")
@RequiredArgsConstructor
public class EnrollmentController {
    private final EnrollmentService service;

    @RequireRole(Role.TEACHER)
    @PutMapping("/offerings/{offeringId}/join-code")
    public Result<JoinCodeVO> configureCode(@PathVariable long offeringId, @RequestBody JoinCodeDTO input) {
        return Result.success(service.configureCode(offeringId, input));
    }

    @RequireRole(Role.STUDENT)
    @PostMapping("/enrollments")
    public Result<EnrollmentVO> enroll(@RequestBody EnrollDTO input) {
        return Result.success(service.enroll(input));
    }

    @RequireRole({Role.SUPER_ADMIN, Role.SCHOOL_ADMIN, Role.TEACHER})
    @GetMapping("/offerings/{offeringId}/enrollments")
    public Result<Page<EnrolledStudentVO>> students(@PathVariable long offeringId, @RequestParam(defaultValue = "") String keyword,
                                                    @RequestParam(defaultValue = "1") int page,
                                                    @RequestParam(defaultValue = "20") int size) {
        return Result.success(service.students(offeringId, keyword, page, size));
    }

    @RequireRole({Role.TEACHER, Role.STUDENT})
    @GetMapping("/my-offerings")
    public Result<Page<MyOfferingVO>> myOfferings(@RequestParam(required = false) Long termId,
                                                  @RequestParam(defaultValue = "1") int page,
                                                  @RequestParam(defaultValue = "20") int size) {
        return Result.success(service.myOfferings(termId, page, size));
    }
}
