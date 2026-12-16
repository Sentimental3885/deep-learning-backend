package com.sentiexception.assignment.controller;

import com.sentiexception.assignment.domain.dto.AssignmentSaveDTO;
import com.sentiexception.assignment.domain.enums.AssignmentType;
import com.sentiexception.assignment.domain.vo.AssignmentVO;
import com.sentiexception.assignment.service.AssignmentService;
import com.sentiexception.common.auth.Role;
import com.sentiexception.common.result.Page;
import com.sentiexception.common.result.Result;
import com.sentiexception.framework.annotation.RequireRole;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/academic/offerings/{offeringId}/assignments")
@RequiredArgsConstructor
public class AssignmentController {
    private final AssignmentService service;

    @GetMapping
    public Result<Page<AssignmentVO>> list(@PathVariable long offeringId, @RequestParam(required = false) AssignmentType type,
                                           @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "20") int size) {
        return Result.success(service.list(offeringId, type, page, size));
    }

    @GetMapping("/{assignmentId}")
    public Result<AssignmentVO> get(@PathVariable long offeringId, @PathVariable long assignmentId) {
        return Result.success(service.get(offeringId, assignmentId));
    }

    @RequireRole(Role.TEACHER)
    @PostMapping
    public Result<AssignmentVO> create(@PathVariable long offeringId, @RequestBody AssignmentSaveDTO input) {
        return Result.success(service.create(offeringId, input));
    }

    @RequireRole(Role.TEACHER)
    @PutMapping("/{assignmentId}")
    public Result<AssignmentVO> update(@PathVariable long offeringId, @PathVariable long assignmentId,
                                       @RequestBody AssignmentSaveDTO input) {
        return Result.success(service.update(offeringId, assignmentId, input));
    }

    @RequireRole(Role.TEACHER)
    @PostMapping("/{assignmentId}/publish")
    public Result<AssignmentVO> publish(@PathVariable long offeringId, @PathVariable long assignmentId) {
        return Result.success(service.publish(offeringId, assignmentId));
    }
}
