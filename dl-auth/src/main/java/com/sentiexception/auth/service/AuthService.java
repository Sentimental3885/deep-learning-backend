package com.sentiexception.auth.service;

import com.sentiexception.auth.component.AuthSessionStore;
import com.sentiexception.auth.component.LoginRateLimiter;
import com.sentiexception.auth.component.SessionAccountValidator;
import com.sentiexception.auth.config.AuthProperties;
import com.sentiexception.auth.domain.dto.LoginDTO;
import com.sentiexception.auth.domain.model.AuthSession;
import com.sentiexception.auth.domain.vo.LoginVO;
import com.sentiexception.auth.domain.vo.TokenPairVO;
import com.sentiexception.auth.domain.vo.UserSummaryVO;
import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.file.service.AvatarUrlService;
import com.sentiexception.framework.context.LoginPrincipal;
import com.sentiexception.system.domain.model.AccountSnapshot;
import com.sentiexception.system.component.AccountPasswords;
import com.sentiexception.system.service.AccountQueryService;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthService {
    private final AccountQueryService accounts;
    private final AvatarUrlService avatars;
    private final AccountPasswords passwords;
    private final LoginRateLimiter limiter;
    private final JwtService jwt;
    private final RefreshTokenService refreshTokens;
    private final AuthSessionStore sessions;
    private final SessionAccountValidator sessionAccounts;
    private final AuthProperties config;
    private final Clock clock;

    public LoginVO login(LoginDTO request, String remoteAddress) {
        if (request.schoolId() == null || request.schoolId() <= 0 || request.stid() == null
                || request.stid().isBlank() || request.stid().length() > 64
                || !request.stid().equals(request.stid().strip())) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        limiter.checkIp(remoteAddress);
        var credentials = accounts.findCredentials(request.schoolId(), request.stid());
        if (credentials != null) {
            limiter.checkAccount(credentials.userId());
        }
        boolean matches = passwords.matches(request.password(), credentials == null ? null : credentials.passwordHash());
        if (credentials == null || !matches || !credentials.account().enabled()) {
            throw new BizException(BizCode.LOGIN_FAILED);
        }
        var account = credentials.account();
        var user = summary(account);
        var now = now();
        var session = new AuthSession(UUID.randomUUID().toString(), account.userId(), account.schoolId(),
                account.accountRole(), account.authVersion(), account.mustChangePassword(), now.plus(config.sessionTtl()));
        var refresh = refreshTokens.issue(session.id());
        var tokens = tokenPair(session, refresh.value(), now);
        sessions.create(session, now, refresh.hash());
        return new LoginVO(tokens.tokenType(), tokens.accessToken(), tokens.refreshToken(), tokens.expiresIn(),
                tokens.refreshExpiresIn(), user);
    }

    public TokenPairVO refresh(String rawToken) {
        var presented = refreshTokens.parse(rawToken);
        var session = sessions.require(presented.sessionId(), clock.instant());
        sessionAccounts.require(session);
        var now = now();
        var replacement = refreshTokens.issue(session.id());
        var tokens = tokenPair(session, replacement.value(), now);
        sessions.rotate(session.id(), presented.hash(), replacement.hash(), now);
        return tokens;
    }

    public void logout(String rawToken) {
        var credential = refreshTokens.parse(rawToken);
        sessions.logout(credential.sessionId(), credential.hash());
    }

    public UserSummaryVO me(LoginPrincipal principal) {
        var account = accounts.findAccount(principal.userId());
        if (account == null || !account.enabled() || account.authVersion() != principal.authVersion()
                || account.schoolId() != principal.schoolId() || account.role() != principal.role().code()
                || account.mustChangePassword() != principal.mustChangePassword()) {
            throw new BizException(BizCode.SESSION_EXPIRED);
        }
        return summary(account);
    }

    private UserSummaryVO summary(AccountSnapshot account) {
        var profile = accounts.findProfile(account);
        return UserSummaryVO.from(account, profile, avatars.forProfile(profile.avatarUploadId()));
    }

    private TokenPairVO tokenPair(AuthSession session, String refreshToken, Instant now) {
        var access = jwt.issue(session, now);
        return new TokenPairVO("Bearer", access.value(), refreshToken, ChronoUnit.SECONDS.between(now, access.expiresAt()),
                ChronoUnit.SECONDS.between(now, session.expiresAt()));
    }

    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.SECONDS);
    }
}
