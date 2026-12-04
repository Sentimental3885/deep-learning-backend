package com.sentiexception.auth;

import com.sentiexception.auth.AuthService.LoginRequest;
import com.sentiexception.auth.AuthService.LoginResult;
import com.sentiexception.auth.AuthService.TokenPair;
import com.sentiexception.auth.AuthService.UserSummary;
import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.result.Result;
import com.sentiexception.framework.auth.AllowPasswordChangeRequired;
import com.sentiexception.framework.auth.BearerToken;
import com.sentiexception.framework.auth.CurrentUser;
import com.sentiexception.framework.auth.PublicApi;
import com.sentiexception.framework.auth.RefreshApi;
import com.sentiexception.system.account.AccountManagementService;
import com.sentiexception.system.account.AccountQueryService;
import com.sentiexception.system.account.AccountQueryService.SchoolOption;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/auth")
class AuthController {
    private final AuthService auth;
    private final AccountQueryService accounts;
    private final AccountManagementService accountManagement;

    AuthController(AuthService auth, AccountQueryService accounts, AccountManagementService accountManagement) {
        this.auth = auth;
        this.accounts = accounts;
        this.accountManagement = accountManagement;
    }

    @PublicApi
    @GetMapping("/schools")
    Result<List<SchoolOption>> schools() {
        return Result.success(accounts.schoolOptions());
    }

    @PublicApi
    @PostMapping("/login")
    ResponseEntity<Result<LoginResult>> login(@RequestBody LoginRequest request, HttpServletRequest servletRequest) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(Result.success(auth.login(request, servletRequest.getRemoteAddr())));
    }

    @RefreshApi
    @PostMapping("/refresh")
    ResponseEntity<Result<TokenPair>> refresh(@RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false)
                                              String authorization) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(Result.success(auth.refresh(BearerToken.require(authorization, BizCode.REFRESH_TOKEN_INVALID))));
    }

    @RefreshApi
    @PostMapping("/logout")
    Result<Void> logout(@RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        auth.logout(BearerToken.require(authorization, BizCode.REFRESH_TOKEN_INVALID));
        return Result.ok();
    }

    @AllowPasswordChangeRequired
    @GetMapping("/me")
    ResponseEntity<Result<UserSummary>> me() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(Result.success(auth.me(CurrentUser.require())));
    }

    @AllowPasswordChangeRequired
    @PostMapping("/change-password")
    Result<Void> changePassword(@RequestBody ChangePassword request) {
        accountManagement.changePassword(CurrentUser.require(), request.currentPassword(), request.newPassword());
        return Result.ok();
    }

    record ChangePassword(String currentPassword, String newPassword) {
        @Override
        public String toString() {
            return "ChangePassword";
        }
    }
}
