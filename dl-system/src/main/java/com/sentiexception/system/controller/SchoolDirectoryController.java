package com.sentiexception.system.controller;

import com.sentiexception.common.auth.Role;
import com.sentiexception.common.result.Page;
import com.sentiexception.common.result.Result;
import com.sentiexception.framework.annotation.RequireRole;
import com.sentiexception.system.domain.dto.ClassDTO;
import com.sentiexception.system.domain.dto.MajorDTO;
import com.sentiexception.system.domain.vo.DirectoryAccountVO;
import com.sentiexception.system.domain.vo.MajorVO;
import com.sentiexception.system.domain.vo.SchoolClassVO;
import com.sentiexception.system.service.SchoolDirectoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/system/schools/{schoolId}")
@RequiredArgsConstructor
public class SchoolDirectoryController {
    private final SchoolDirectoryService service;

    @RequireRole({Role.SUPER_ADMIN, Role.SCHOOL_ADMIN})
    @GetMapping("/accounts")
    public Result<Page<DirectoryAccountVO>> accounts(@PathVariable long schoolId, @RequestParam(required = false) Integer role,
                                                     @RequestParam(required = false) Integer status,
                                                     @RequestParam(defaultValue = "") String keyword,
                                                     @RequestParam(defaultValue = "1") int page,
                                                     @RequestParam(defaultValue = "20") int size) {
        return Result.success(service.accounts(schoolId, role, status, keyword, page, size));
    }

    @RequireRole({Role.SUPER_ADMIN, Role.SCHOOL_ADMIN})
    @GetMapping("/majors")
    public Result<Page<MajorVO>> majors(@PathVariable long schoolId, @RequestParam(defaultValue = "1") int page,
                                        @RequestParam(defaultValue = "20") int size) {
        return Result.success(service.majors(schoolId, page, size));
    }

    @RequireRole({Role.SUPER_ADMIN, Role.SCHOOL_ADMIN})
    @PostMapping("/majors")
    public Result<MajorVO> createMajor(@PathVariable long schoolId, @RequestBody MajorDTO input) {
        return Result.success(service.createMajor(schoolId, input));
    }

    @RequireRole({Role.SUPER_ADMIN, Role.SCHOOL_ADMIN})
    @PutMapping("/majors/{majorId}")
    public Result<MajorVO> updateMajor(@PathVariable long schoolId, @PathVariable long majorId,
                                       @RequestBody MajorDTO input) {
        return Result.success(service.updateMajor(schoolId, majorId, input));
    }

    @RequireRole({Role.SUPER_ADMIN, Role.SCHOOL_ADMIN})
    @GetMapping("/classes")
    public Result<Page<SchoolClassVO>> classes(@PathVariable long schoolId, @RequestParam(required = false) Long majorId,
                                               @RequestParam(defaultValue = "1") int page,
                                               @RequestParam(defaultValue = "20") int size) {
        return Result.success(service.classes(schoolId, majorId, page, size));
    }

    @RequireRole({Role.SUPER_ADMIN, Role.SCHOOL_ADMIN})
    @PostMapping("/classes")
    public Result<SchoolClassVO> createClass(@PathVariable long schoolId, @RequestBody ClassDTO input) {
        return Result.success(service.createClass(schoolId, input));
    }

    @RequireRole({Role.SUPER_ADMIN, Role.SCHOOL_ADMIN})
    @PutMapping("/classes/{clazzId}")
    public Result<SchoolClassVO> updateClass(@PathVariable long schoolId, @PathVariable long clazzId,
                                             @RequestBody ClassDTO input) {
        return Result.success(service.updateClass(schoolId, clazzId, input));
    }
}
