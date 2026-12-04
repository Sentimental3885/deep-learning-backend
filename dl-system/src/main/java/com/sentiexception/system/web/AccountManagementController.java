package com.sentiexception.system.web;

import com.sentiexception.common.auth.Role;
import com.sentiexception.common.result.Result;
import com.sentiexception.framework.auth.CurrentUser;
import com.sentiexception.framework.auth.RequireRole;
import com.sentiexception.system.account.AccountManagementService;
import com.sentiexception.system.account.AccountManagementService.CreateAccount;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/system/schools/{schoolId}/accounts")
class AccountManagementController {
    private final AccountManagementService accounts;

    AccountManagementController(AccountManagementService accounts) {
        this.accounts = accounts;
    }

    @PostMapping
    @RequireRole({Role.SCHOOL_ADMIN, Role.SUPER_ADMIN})
    Result<Long> create(@PathVariable long schoolId, @RequestBody CreateAccount request) {
        return Result.success(accounts.createAccounts(CurrentUser.require(), schoolId, List.of(request)).getFirst());
    }

    @PostMapping("/import")
    @RequireRole({Role.SCHOOL_ADMIN, Role.SUPER_ADMIN})
    Result<List<Long>> importAccounts(@PathVariable long schoolId, @RequestBody List<CreateAccount> requests) {
        return Result.success(accounts.createAccounts(CurrentUser.require(), schoolId, requests));
    }

    @PostMapping("/{userId}/reset-password")
    @RequireRole({Role.SCHOOL_ADMIN, Role.SUPER_ADMIN})
    Result<Void> resetPassword(@PathVariable long schoolId, @PathVariable long userId,
                               @RequestBody ResetPassword request) {
        accounts.resetPassword(CurrentUser.require(), schoolId, userId, request.temporaryPassword());
        return Result.ok();
    }

    @PatchMapping("/{userId}/status")
    @RequireRole({Role.SCHOOL_ADMIN, Role.SUPER_ADMIN})
    Result<Void> setStatus(@PathVariable long schoolId, @PathVariable long userId, @RequestBody ChangeStatus request) {
        accounts.setStatus(CurrentUser.require(), schoolId, userId, request.status());
        return Result.ok();
    }

    record ResetPassword(String temporaryPassword) {
        @Override
        public String toString() {
            return "ResetPassword";
        }
    }

    record ChangeStatus(Integer status) {
    }
}
