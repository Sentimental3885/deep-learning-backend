package com.sentiexception.auth.component;

import com.sentiexception.auth.service.JwtService;
import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.framework.auth.AccessTokenAuthenticator;
import com.sentiexception.framework.context.LoginPrincipal;
import java.time.Clock;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class JwtAccessTokenAuthenticator implements AccessTokenAuthenticator {
    private final JwtService jwt;
    private final AuthSessionStore sessions;
    private final SessionAccountValidator accounts;
    private final Clock clock;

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
