package com.sentiexception.auth.controller;

import com.sentiexception.auth.domain.dto.BindEmailCodeDTO;
import com.sentiexception.auth.domain.dto.NewEmailCodeDTO;
import com.sentiexception.auth.domain.dto.OldEmailCodeDTO;
import com.sentiexception.auth.domain.dto.VerifyEmailDTO;
import com.sentiexception.auth.domain.vo.EmailSecurityVO;
import com.sentiexception.auth.service.EmailSecurityService;
import com.sentiexception.common.result.Result;
import com.sentiexception.framework.context.CurrentUser;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class EmailSecurityController {
    private final EmailSecurityService emails;

    @GetMapping("/api/system/me/security")
    public ResponseEntity<Result<EmailSecurityVO>> security() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(Result.success(emails.security(CurrentUser.require())));
    }

    @PostMapping("/api/auth/email/bind/code")
    public Result<Void> sendBindCode(@RequestBody BindEmailCodeDTO body, HttpServletRequest request) {
        emails.sendBindCode(CurrentUser.require(), body, request.getRemoteAddr());
        return Result.ok();
    }

    @PostMapping("/api/auth/email/bind")
    public Result<Void> bind(@RequestBody VerifyEmailDTO body, HttpServletRequest request) {
        emails.bind(CurrentUser.require(), body, request.getRemoteAddr());
        return Result.ok();
    }

    @PostMapping("/api/auth/email/change/old-code")
    public Result<Void> sendOldCode(@RequestBody OldEmailCodeDTO body, HttpServletRequest request) {
        emails.sendOldCode(CurrentUser.require(), body, request.getRemoteAddr());
        return Result.ok();
    }

    @PostMapping("/api/auth/email/change/new-code")
    public Result<Void> sendNewCode(@RequestBody NewEmailCodeDTO body, HttpServletRequest request) {
        emails.sendNewCode(CurrentUser.require(), body, request.getRemoteAddr());
        return Result.ok();
    }

    @PutMapping("/api/auth/email")
    public Result<Void> change(@RequestBody VerifyEmailDTO body, HttpServletRequest request) {
        emails.change(CurrentUser.require(), body, request.getRemoteAddr());
        return Result.ok();
    }
}
