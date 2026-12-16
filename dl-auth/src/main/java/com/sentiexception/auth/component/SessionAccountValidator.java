package com.sentiexception.auth.component;

import com.sentiexception.auth.domain.model.AuthSession;
import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.system.domain.model.AccountSnapshot;
import com.sentiexception.system.service.AccountQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class SessionAccountValidator {
    private final AccountQueryService accounts;

    public AccountSnapshot require(AuthSession session) {
        AccountSnapshot account = accounts.findAccount(session.userId());
        if (account == null || !account.enabled() || account.authVersion() != session.authVersion()
                || account.schoolId() != session.schoolId() || account.role() != session.role().code()
                || account.mustChangePassword() != session.mustChangePassword()) {
            throw new BizException(BizCode.SESSION_EXPIRED);
        }
        return account;
    }
}
