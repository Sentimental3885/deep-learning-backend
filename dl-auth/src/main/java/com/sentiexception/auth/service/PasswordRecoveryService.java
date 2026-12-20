package com.sentiexception.auth.service;

import com.sentiexception.auth.component.LoginRateLimiter;
import com.sentiexception.auth.domain.dto.ForgotPasswordDTO;
import com.sentiexception.auth.domain.dto.ResetPasswordDTO;
import com.sentiexception.auth.domain.enums.EmailCodeScene;
import com.sentiexception.auth.domain.model.EmailCodeTarget;
import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.system.domain.model.AccountSnapshot;
import com.sentiexception.system.service.AccountManagementService;
import com.sentiexception.system.service.AccountQueryService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class PasswordRecoveryService {
    private final AccountQueryService accounts;
    private final AccountManagementService management;
    private final EmailVerificationService codes;
    private final LoginRateLimiter limiter;
    private final TaskExecutor executor;

    public PasswordRecoveryService(AccountQueryService accounts, AccountManagementService management,
                                   EmailVerificationService codes, LoginRateLimiter limiter,
                                   @Qualifier("recoveryExecutor") TaskExecutor executor) {
        this.accounts = accounts;
        this.management = management;
        this.codes = codes;
        this.limiter = limiter;
        this.executor = executor;
    }

    public void requestCode(ForgotPasswordDTO request, String ip) {
        String email = validate(request.schoolId(), request.stid(), request.email());
        limiter.checkRecoveryIp(ip, true);
        codes.requireConfigured();
        // 匹配和发信均在后台执行，公开响应不暴露账号状态、邮箱匹配结果或 SMTP 耗时。
        try {
            executor.execute(() -> sendIfEligible(request, email, ip));
        } catch (TaskRejectedException ex) {
            throw new BizException(BizCode.EMAIL_CODE_UNAVAILABLE, ex);
        }
    }

    private void sendIfEligible(ForgotPasswordDTO request, String email, String ip) {
        try {
            var account = accounts.findRecoveryAccount(request.schoolId(), request.stid(), email);
            if (account != null) {
                codes.send(target(account, email), ip);
            }
        } catch (BizException ex) {
            if (ex.getBizCode() != BizCode.EMAIL_CODE_LIMITED) {
                log.warn("密码找回邮件处理失败，业务码 {}", ex.getBizCode().getCode());
            }
        } catch (RuntimeException ex) {
            log.error("密码找回邮件处理异常，类型 {}", ex.getClass().getSimpleName());
        }
    }

    public void reset(ResetPasswordDTO request, String ip) {
        String email = validate(request.schoolId(), request.stid(), request.email());
        limiter.checkRecoveryIp(ip, false);
        codes.requireConfigured();
        management.validateNewPassword(request.newPassword());
        var account = accounts.findRecoveryAccount(request.schoolId(), request.stid(), email);
        if (account == null) {
            throw new BizException(BizCode.EMAIL_CODE_INVALID);
        }
        codes.verifyAndConsume(target(account, email), request.code());
        management.recoverPassword(account, email, request.newPassword(), ip);
    }

    private static String validate(Long schoolId, String stid, String email) {
        if (schoolId == null || schoolId <= 0 || stid == null || stid.isBlank()
                || stid.length() > 64 || !stid.equals(stid.strip())) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        return EmailCodeTarget.normalizeEmail(email);
    }

    private static EmailCodeTarget target(AccountSnapshot account, String email) {
        return new EmailCodeTarget(EmailCodeScene.RESET_PASSWORD, account.schoolId(),
                account.userId(), account.authVersion(), email);
    }
}
