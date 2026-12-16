package com.sentiexception.system.controller;

import com.sentiexception.common.auth.Role;
import com.sentiexception.common.result.Page;
import com.sentiexception.common.result.Result;
import com.sentiexception.framework.annotation.RequireRole;
import com.sentiexception.system.domain.dto.CreateSchoolAdminDTO;
import com.sentiexception.system.domain.dto.SchoolDTO;
import com.sentiexception.system.domain.vo.DirectoryAccountVO;
import com.sentiexception.system.domain.vo.SchoolOptionVO;
import com.sentiexception.system.service.SchoolManagementService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/system/schools")
@RequiredArgsConstructor
public class SchoolManagementController {
    private final SchoolManagementService service;

    @RequireRole(Role.SUPER_ADMIN)
    @PostMapping
    public Result<SchoolOptionVO> create(@RequestBody SchoolDTO input) {
        return Result.success(service.create(input));
    }

    @RequireRole(Role.SUPER_ADMIN)
    @PutMapping("/{schoolId}")
    public Result<SchoolOptionVO> rename(@PathVariable long schoolId, @RequestBody SchoolDTO input) {
        return Result.success(service.rename(schoolId, input));
    }

    @RequireRole(Role.SUPER_ADMIN)
    @PostMapping("/{schoolId}/admins")
    public Result<Long> createAdmin(@PathVariable long schoolId, @RequestBody CreateSchoolAdminDTO input) {
        return Result.success(service.createAdmin(schoolId, input));
    }

    @RequireRole(Role.SUPER_ADMIN)
    @GetMapping("/{schoolId}/admins")
    public Result<Page<DirectoryAccountVO>> admins(@PathVariable long schoolId,
                                                  @RequestParam(defaultValue = "1") int page,
                                                  @RequestParam(defaultValue = "20") int size) {
        return Result.success(service.admins(schoolId, page, size));
    }
}
