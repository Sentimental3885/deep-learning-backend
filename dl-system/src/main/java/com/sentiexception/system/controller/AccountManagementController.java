package com.sentiexception.system.controller;

import com.sentiexception.common.auth.Role;
import com.sentiexception.common.result.Result;
import com.sentiexception.framework.annotation.RequireRole;
import com.sentiexception.framework.context.CurrentUser;
import com.sentiexception.system.domain.dto.ChangeStatusDTO;
import com.sentiexception.system.domain.dto.CreateAccountDTO;
import com.sentiexception.system.domain.dto.ResetPasswordDTO;
import com.sentiexception.system.service.AccountManagementService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/system/schools/{schoolId}/accounts")
@RequiredArgsConstructor
public class AccountManagementController {
    private final AccountManagementService accounts;

    @PostMapping
    @RequireRole({Role.SCHOOL_ADMIN, Role.SUPER_ADMIN})
    public Result<Long> create(@PathVariable long schoolId, @RequestBody CreateAccountDTO request) {
        return Result.success(accounts.createAccounts(CurrentUser.require(), schoolId, List.of(request)).getFirst());
    }

    @PostMapping("/import")
    @RequireRole({Role.SCHOOL_ADMIN, Role.SUPER_ADMIN})
    public Result<List<Long>> importAccounts(@PathVariable long schoolId, @RequestBody List<CreateAccountDTO> requests) {
        return Result.success(accounts.createAccounts(CurrentUser.require(), schoolId, requests));
    }

    @PostMapping("/{userId}/reset-password")
    @RequireRole({Role.SCHOOL_ADMIN, Role.SUPER_ADMIN})
    public Result<Void> resetPassword(@PathVariable long schoolId, @PathVariable long userId,
                                      @RequestBody ResetPasswordDTO request) {
        accounts.resetPassword(CurrentUser.require(), schoolId, userId, request.temporaryPassword());
        return Result.ok();
    }

    @PatchMapping("/{userId}/status")
    @RequireRole({Role.SCHOOL_ADMIN, Role.SUPER_ADMIN})
    public Result<Void> setStatus(@PathVariable long schoolId, @PathVariable long userId,
                                  @RequestBody ChangeStatusDTO request) {
        accounts.setStatus(CurrentUser.require(), schoolId, userId, request.status());
        return Result.ok();
    }
}
