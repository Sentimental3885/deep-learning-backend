package com.sentiexception.auth;

import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.framework.auth.AccessTokenAuthenticator;
import com.sentiexception.framework.auth.LoginPrincipal;
import org.springframework.stereotype.Component;

import java.time.Clock;

@Component
class JwtAccessTokenAuthenticator implements AccessTokenAuthenticator {
    private final JwtService jwt;
    private final AuthSessionStore sessions;
    private final SessionAccountValidator accounts;
    private final Clock clock;

    JwtAccessTokenAuthenticator(JwtService jwt, AuthSessionStore sessions, SessionAccountValidator accounts,
                                Clock clock) {
        this.jwt = jwt;
        this.sessions = sessions;
        this.accounts = accounts;
        this.clock = clock;
    }

    @Override
    public LoginPrincipal authenticate(String token) {
        var identity = jwt.verify(token);
        var session = sessions.require(identity.sessionId(), clock.instant());
        if (session.userId() != identity.userId()) {
            throw new BizException(BizCode.ACCESS_TOKEN_INVALID);
        }
        accounts.require(session);
        return new LoginPrincipal(session.userId(), session.schoolId(), session.role(), session.id(),
                session.authVersion(), session.mustChangePassword());
    }
}
