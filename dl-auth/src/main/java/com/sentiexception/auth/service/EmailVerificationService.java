package com.sentiexception.auth.service;

import com.sentiexception.auth.config.EmailCodeProperties;
import com.sentiexception.auth.domain.model.EmailCodeTarget;
import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import java.security.SecureRandom;
import java.util.Locale;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class EmailVerificationService {
    private final EmailCodeStore store;
    private final EmailCodeMailer mailer;
    private final EmailCodeProperties settings;
    private final SecureRandom random = new SecureRandom();

    public void send(EmailCodeTarget target, String clientIp) {
        requireConfigured();
        if (clientIp == null || clientIp.isBlank()) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        String code = String.format(Locale.ROOT, "%06d", random.nextInt(1_000_000));
        String id = UUID.randomUUID().toString();
        try {
            if (!store.reserve(target, clientIp, code, id)) {
                throw new BizException(BizCode.EMAIL_CODE_LIMITED);
            }
            try {
                mailer.send(target, code, settings.ttlSeconds());
            } catch (RuntimeException ex) {
                store.cancel(target, id);
                throw new BizException(BizCode.EMAIL_CODE_UNAVAILABLE, ex);
            }
        } catch (DataAccessException ex) {
            throw new BizException(BizCode.EMAIL_CODE_UNAVAILABLE, ex);
        }
    }

    public void verifyAndConsume(EmailCodeTarget target, String code) {
        requireConfigured();
        try {
            if (code == null || !code.matches("[0-9]{6}") || !store.consume(target, code)) {
                throw new BizException(BizCode.EMAIL_CODE_INVALID);
            }
        } catch (DataAccessException ex) {
            throw new BizException(BizCode.EMAIL_CODE_UNAVAILABLE, ex);
        }
    }

    void requireConfigured() {
        if (settings.secret().isBlank()) {
            throw new BizException(BizCode.EMAIL_CODE_UNAVAILABLE);
        }
    }
}
