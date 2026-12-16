package com.sentiexception.academic.controller;

import com.sentiexception.academic.domain.dto.MaterialDTO;
import com.sentiexception.academic.domain.dto.MaterialVisibilityDTO;
import com.sentiexception.academic.domain.enums.MaterialType;
import com.sentiexception.academic.domain.vo.MaterialVO;
import com.sentiexception.academic.service.MaterialService;
import com.sentiexception.common.auth.Role;
import com.sentiexception.common.result.Page;
import com.sentiexception.common.result.Result;
import com.sentiexception.framework.annotation.RequireRole;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/academic/offerings/{offeringId}/materials")
@RequiredArgsConstructor
public class MaterialController {
    private final MaterialService service;

    @GetMapping
    public Result<Page<MaterialVO>> list(@PathVariable long offeringId, @RequestParam(required = false) MaterialType type,
                                         @RequestParam(defaultValue = "1") int page,
                                         @RequestParam(defaultValue = "20") int size) {
        return Result.success(service.list(offeringId, type, page, size));
    }

    @GetMapping("/{materialId}")
    public Result<MaterialVO> get(@PathVariable long offeringId, @PathVariable long materialId) {
        return Result.success(service.get(offeringId, materialId));
    }

    @RequireRole(Role.TEACHER)
    @PostMapping
    public Result<MaterialVO> create(@PathVariable long offeringId, @RequestBody MaterialDTO input) {
        return Result.success(service.create(offeringId, input));
    }

    @RequireRole(Role.TEACHER)
    @PutMapping("/{materialId}")
    public Result<MaterialVO> update(@PathVariable long offeringId, @PathVariable long materialId,
                                     @RequestBody MaterialDTO input) {
        return Result.success(service.update(offeringId, materialId, input));
    }

    @RequireRole(Role.TEACHER)
    @PatchMapping("/{materialId}/visibility")
    public Result<MaterialVO> visibility(@PathVariable long offeringId, @PathVariable long materialId,
                                         @RequestBody MaterialVisibilityDTO input) {
        return Result.success(service.visibility(offeringId, materialId, input));
    }
}
