package com.sentiexception.system.service;

import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.framework.context.LoginPrincipal;
import com.sentiexception.system.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AccountEmailService {
    private final UserMapper users;

    public String current(LoginPrincipal actor) {
        return users.findEmail(actor.userId(), actor.schoolId());
    }

    public void requireAvailable(LoginPrincipal actor, String email) {
        if (users.emailExists(actor.schoolId(), email)) {
            throw new BizException(BizCode.EMAIL_IN_USE);
        }
    }

    @Transactional
    public void saveVerified(LoginPrincipal actor, String oldEmail, String email, String ip) {
        try {
            if (users.updateEmail(actor.userId(), actor.schoolId(), actor.authVersion(), oldEmail, email) != 1) {
                throw new BizException(BizCode.ACCOUNT_CHANGED);
            }
        } catch (DuplicateKeyException ex) {
            throw new BizException(BizCode.EMAIL_IN_USE, ex);
        }
        users.logSecurityAction(actor.userId(), actor.schoolId(), oldEmail == null ? "BIND_EMAIL" : "CHANGE_EMAIL", ip);
    }
}
