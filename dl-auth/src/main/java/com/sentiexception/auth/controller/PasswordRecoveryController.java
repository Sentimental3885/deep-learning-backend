package com.sentiexception.auth.controller;

import com.sentiexception.auth.domain.dto.ForgotPasswordDTO;
import com.sentiexception.auth.domain.dto.ResetPasswordDTO;
import com.sentiexception.auth.service.PasswordRecoveryService;
import com.sentiexception.common.result.Result;
import com.sentiexception.framework.annotation.PublicApi;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class PasswordRecoveryController {
    private final PasswordRecoveryService recovery;

    @PublicApi
    @PostMapping("/forgot-password/code")
    public ResponseEntity<Result<Void>> requestCode(@RequestBody ForgotPasswordDTO body, HttpServletRequest request) {
        recovery.requestCode(body, request.getRemoteAddr());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(Result.success(null,
                "若信息匹配，验证码将发送至绑定邮箱。若未绑定邮箱或无法收信，请联系学校管理员。"));
    }

    @PublicApi
    @PostMapping("/reset-password")
    public ResponseEntity<Result<Void>> reset(@RequestBody ResetPasswordDTO body, HttpServletRequest request) {
        recovery.reset(body, request.getRemoteAddr());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(Result.success(null,
                "密码已重置，所有设备的登录已失效，请使用新密码重新登录。"));
    }
}
