package com.sentiexception.assignment.controller;

import com.sentiexception.assignment.domain.dto.GradeDTO;
import com.sentiexception.assignment.domain.dto.SubmissionDTO;
import com.sentiexception.assignment.domain.vo.FeedbackVO;
import com.sentiexception.assignment.domain.vo.SubmissionVO;
import com.sentiexception.assignment.service.GradeService;
import com.sentiexception.assignment.service.SubmissionService;
import com.sentiexception.common.auth.Role;
import com.sentiexception.common.result.Page;
import com.sentiexception.common.result.Result;
import com.sentiexception.framework.annotation.RequireRole;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/academic/offerings/{offeringId}/assignments/{assignmentId}")
@RequiredArgsConstructor
public class SubmissionController {
    private final SubmissionService service;
    private final GradeService grades;

    @RequireRole(Role.STUDENT)
    @GetMapping("/my-submission")
    public Result<SubmissionVO> mine(@PathVariable long offeringId, @PathVariable long assignmentId) {
        return Result.success(service.mine(offeringId, assignmentId));
    }

    @RequireRole(Role.STUDENT)
    @PostMapping("/my-submission")
    public Result<SubmissionVO> submit(@PathVariable long offeringId, @PathVariable long assignmentId,
                                       @RequestBody SubmissionDTO input) {
        return Result.success(service.submit(offeringId, assignmentId, input));
    }

    @RequireRole(Role.TEACHER)
    @GetMapping("/submissions")
    public Result<Page<SubmissionVO>> list(@PathVariable long offeringId, @PathVariable long assignmentId,
                                           @RequestParam(defaultValue = "1") int page,
                                           @RequestParam(defaultValue = "20") int size) {
        return Result.success(service.list(offeringId, assignmentId, page, size));
    }

    @RequireRole(Role.TEACHER)
    @GetMapping("/submissions/{submissionId}")
    public Result<SubmissionVO> get(@PathVariable long offeringId, @PathVariable long assignmentId,
                                    @PathVariable long submissionId) {
        return Result.success(service.get(offeringId, assignmentId, submissionId));
    }

    @RequireRole(Role.TEACHER)
    @PutMapping("/submissions/{submissionId}/grade")
    public Result<FeedbackVO> draft(@PathVariable long offeringId, @PathVariable long assignmentId,
                                    @PathVariable long submissionId, @RequestBody GradeDTO input) {
        return Result.success(grades.draft(offeringId, assignmentId, submissionId, input));
    }

    @RequireRole(Role.TEACHER)
    @PostMapping("/submissions/{submissionId}/grade/publish")
    public Result<FeedbackVO> publish(@PathVariable long offeringId, @PathVariable long assignmentId,
                                      @PathVariable long submissionId) {
        return Result.success(grades.publish(offeringId, assignmentId, submissionId));
    }

    @RequireRole(Role.STUDENT)
    @GetMapping("/my-feedback")
    public Result<FeedbackVO> feedback(@PathVariable long offeringId, @PathVariable long assignmentId) {
        return Result.success(grades.feedback(offeringId, assignmentId));
    }
}
