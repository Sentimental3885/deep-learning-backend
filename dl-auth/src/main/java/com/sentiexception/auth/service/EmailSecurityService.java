package com.sentiexception.auth.service;

import com.sentiexception.auth.component.LoginRateLimiter;
import com.sentiexception.auth.domain.dto.BindEmailCodeDTO;
import com.sentiexception.auth.domain.dto.NewEmailCodeDTO;
import com.sentiexception.auth.domain.dto.OldEmailCodeDTO;
import com.sentiexception.auth.domain.dto.VerifyEmailDTO;
import com.sentiexception.auth.domain.enums.EmailCodeScene;
import com.sentiexception.auth.domain.model.EmailCodeTarget;
import com.sentiexception.auth.domain.vo.EmailSecurityVO;
import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.framework.context.LoginPrincipal;
import com.sentiexception.infrastructure.email.HtmlEmailSender;
import com.sentiexception.system.service.AccountEmailService;
import com.sentiexception.system.service.AccountManagementService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import static com.sentiexception.auth.domain.enums.EmailCodeScene.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmailSecurityService {
    private final AccountEmailService accounts;
    private final AccountManagementService management;
    private final LoginRateLimiter limiter;
    private final EmailVerificationService codes;
    private final HtmlEmailSender sender;

    public EmailSecurityVO security(LoginPrincipal actor) {
        return EmailSecurityVO.from(accounts.current(actor));
    }

    public void sendBindCode(LoginPrincipal actor, BindEmailCodeDTO body, String ip) {
        requireUnbound(actor);
        var target = target(actor, BIND_EMAIL, body.email());
        verifyPassword(actor, body.currentPassword());
        accounts.requireAvailable(actor, target.email());
        codes.send(target, ip);
    }

    public void bind(LoginPrincipal actor, VerifyEmailDTO body, String ip) {
        requireUnbound(actor);
        var target = target(actor, BIND_EMAIL, body.email());
        codes.verifyAndConsume(target, body.code());
        accounts.saveVerified(actor, null, target.email(), ip);
    }

    public void sendOldCode(LoginPrincipal actor, OldEmailCodeDTO body, String ip) {
        var old = requireBound(actor);
        verifyPassword(actor, body.currentPassword());
        codes.send(target(actor, CHANGE_EMAIL_OLD, old), ip);
    }

    public void sendNewCode(LoginPrincipal actor, NewEmailCodeDTO body, String ip) {
        var old = requireBound(actor);
        var next = newTarget(actor, old, body.email());
        codes.verifyAndConsume(target(actor, CHANGE_EMAIL_OLD, old), body.oldCode());
        accounts.requireAvailable(actor, next.email());
        codes.send(next, ip);
    }

    public void change(LoginPrincipal actor, VerifyEmailDTO body, String ip) {
        var old = requireBound(actor);
        var next = newTarget(actor, old, body.email());
        codes.verifyAndConsume(next, body.code());
        accounts.saveVerified(actor, old, next.email(), ip);
        // 事务已提交，通知失败不能让用户误以为换绑失败。
        try {
            sender.send(old, "【Deep Learning】邮箱换绑成功",
                    "<p>您的教育辅助系统账号已换绑邮箱，原有登录会话已失效。</p><p>如非本人操作，请立即联系学校管理员。</p>");
        } catch (RuntimeException ex) {
            log.warn("换绑通知发送失败，用户 ID = {}", actor.userId());
        }
    }

    private void verifyPassword(LoginPrincipal actor, String password) {
        limiter.checkEmailPassword(actor.userId());
        management.verifyPassword(actor, password);
    }

    private void requireUnbound(LoginPrincipal actor) {
        if (accounts.current(actor) != null) {
            throw new BizException(BizCode.EMAIL_ALREADY_BOUND);
        }
    }

    private String requireBound(LoginPrincipal actor) {
        var old = accounts.current(actor);
        if (old == null) {
            throw new BizException(BizCode.EMAIL_NOT_BOUND);
        }
        return old;
    }

    private static EmailCodeTarget newTarget(LoginPrincipal actor, String old, String email) {
        var next = target(actor, CHANGE_EMAIL_NEW, email);
        if (next.email().equals(old)) {
            throw new BizException(BizCode.EMAIL_UNCHANGED);
        }
        return next;
    }

    private static EmailCodeTarget target(LoginPrincipal actor, EmailCodeScene scene, String email) {
        return new EmailCodeTarget(scene, actor.schoolId(), actor.userId(), actor.authVersion(), email, actor.sessionId());
    }
}
