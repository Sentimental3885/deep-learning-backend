package com.sentiexception.auth;

import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.system.account.AccountQueryService;
import com.sentiexception.system.account.AccountQueryService.Account;
import org.springframework.stereotype.Component;

@Component
class SessionAccountValidator {
    private final AccountQueryService accounts;

    SessionAccountValidator(AccountQueryService accounts) {
        this.accounts = accounts;
    }

    Account require(AuthSession session) {
        Account account = accounts.findAccount(session.userId());
        if (account == null || !account.enabled() || account.authVersion() != session.authVersion()
                || account.schoolId() != session.schoolId() || account.role() != session.role().code()
                || account.mustChangePassword() != session.mustChangePassword()) {
            throw new BizException(BizCode.SESSION_EXPIRED);
        }
        return account;
    }
}
