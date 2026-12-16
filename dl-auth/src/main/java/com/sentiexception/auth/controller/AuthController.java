package com.sentiexception.auth.controller;

import com.sentiexception.auth.domain.dto.ChangePasswordDTO;
import com.sentiexception.auth.domain.dto.LoginDTO;
import com.sentiexception.auth.domain.vo.LoginVO;
import com.sentiexception.auth.domain.vo.TokenPairVO;
import com.sentiexception.auth.domain.vo.UserSummaryVO;
import com.sentiexception.auth.service.AuthService;
import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.result.Result;
import com.sentiexception.framework.annotation.AllowPasswordChangeRequired;
import com.sentiexception.framework.annotation.PublicApi;
import com.sentiexception.framework.annotation.RefreshApi;
import com.sentiexception.framework.auth.BearerToken;
import com.sentiexception.framework.context.CurrentUser;
import com.sentiexception.system.domain.vo.SchoolOptionVO;
import com.sentiexception.system.service.AccountManagementService;
import com.sentiexception.system.service.AccountQueryService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {
    private final AuthService auth;
    private final AccountQueryService accounts;
    private final AccountManagementService accountManagement;

    @PublicApi
    @GetMapping("/schools")
    public Result<List<SchoolOptionVO>> schools() {
        return Result.success(accounts.schoolOptions());
    }

    @PublicApi
    @PostMapping("/login")
    public ResponseEntity<Result<LoginVO>> login(@RequestBody LoginDTO request, HttpServletRequest servletRequest) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(Result.success(auth.login(request, servletRequest.getRemoteAddr())));
    }

    @RefreshApi
    @PostMapping("/refresh")
    public ResponseEntity<Result<TokenPairVO>> refresh(@RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false)
                                              String authorization) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(Result.success(auth.refresh(BearerToken.require(authorization, BizCode.REFRESH_TOKEN_INVALID))));
    }

    @RefreshApi
    @PostMapping("/logout")
    public Result<Void> logout(@RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        auth.logout(BearerToken.require(authorization, BizCode.REFRESH_TOKEN_INVALID));
        return Result.ok();
    }

    @AllowPasswordChangeRequired
    @GetMapping("/me")
    public ResponseEntity<Result<UserSummaryVO>> me() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(Result.success(auth.me(CurrentUser.require())));
    }

    @AllowPasswordChangeRequired
    @PostMapping("/change-password")
    public Result<Void> changePassword(@RequestBody ChangePasswordDTO request) {
        accountManagement.changePassword(CurrentUser.require(), request.currentPassword(), request.newPassword());
        return Result.ok();
    }
}
