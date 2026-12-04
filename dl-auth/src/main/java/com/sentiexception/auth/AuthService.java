package com.sentiexception.auth;

import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.framework.auth.LoginPrincipal;
import com.sentiexception.system.account.AccountPasswords;
import com.sentiexception.system.account.AccountQueryService;
import com.sentiexception.system.account.AccountQueryService.Account;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

@Service
class AuthService {
    private final AccountQueryService accounts;
    private final AccountPasswords passwords;
    private final LoginRateLimiter limiter;
    private final JwtService jwt;
    private final RefreshTokenService refreshTokens;
    private final AuthSessionStore sessions;
    private final SessionAccountValidator sessionAccounts;
    private final AuthProperties config;
    private final Clock clock;

    AuthService(AccountQueryService accounts, AccountPasswords passwords, LoginRateLimiter limiter, JwtService jwt,
                RefreshTokenService refreshTokens, AuthSessionStore sessions, SessionAccountValidator sessionAccounts,
                AuthProperties config, Clock clock) {
        this.accounts = accounts;
        this.passwords = passwords;
        this.limiter = limiter;
        this.jwt = jwt;
        this.refreshTokens = refreshTokens;
        this.sessions = sessions;
        this.sessionAccounts = sessionAccounts;
        this.config = config;
        this.clock = clock;
    }

    LoginResult login(LoginRequest request, String remoteAddress) {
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
        var now = now();
        var session = new AuthSession(UUID.randomUUID().toString(), account.userId(), account.schoolId(),
                account.accountRole(), account.authVersion(), account.mustChangePassword(), now.plus(config.sessionTtl()));
        var refresh = refreshTokens.issue(session.id());
        var tokens = tokenPair(session, refresh.value(), now);
        sessions.create(session, now, refresh.hash());
        return new LoginResult(tokens.tokenType(), tokens.accessToken(), tokens.refreshToken(), tokens.expiresIn(),
                tokens.refreshExpiresIn(), UserSummary.from(account));
    }

    TokenPair refresh(String rawToken) {
        var presented = refreshTokens.parse(rawToken);
        var session = sessions.require(presented.sessionId(), clock.instant());
        sessionAccounts.require(session);
        var now = now();
        var replacement = refreshTokens.issue(session.id());
        var tokens = tokenPair(session, replacement.value(), now);
        sessions.rotate(session.id(), presented.hash(), replacement.hash(), now);
        return tokens;
    }

    void logout(String rawToken) {
        var credential = refreshTokens.parse(rawToken);
        sessions.logout(credential.sessionId(), credential.hash());
    }

    UserSummary me(LoginPrincipal principal) {
        var account = accounts.findAccount(principal.userId());
        if (account == null || !account.enabled() || account.authVersion() != principal.authVersion()
                || account.schoolId() != principal.schoolId() || account.role() != principal.role().code()
                || account.mustChangePassword() != principal.mustChangePassword()) {
            throw new BizException(BizCode.SESSION_EXPIRED);
        }
        return UserSummary.from(account);
    }

    private TokenPair tokenPair(AuthSession session, String refreshToken, Instant now) {
        var access = jwt.issue(session, now);
        return new TokenPair("Bearer", access.value(), refreshToken, ChronoUnit.SECONDS.between(now, access.expiresAt()),
                ChronoUnit.SECONDS.between(now, session.expiresAt()));
    }

    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.SECONDS);
    }

    record LoginRequest(Long schoolId, String stid, String password) {
        @Override
        public String toString() {
            return "LoginRequest[schoolId=" + schoolId + "]";
        }
    }

    record TokenPair(String tokenType, String accessToken, String refreshToken, long expiresIn, long refreshExpiresIn) {
        @Override
        public String toString() {
            return "TokenPair[expiresIn=" + expiresIn + ", refreshExpiresIn=" + refreshExpiresIn + "]";
        }
    }

    record LoginResult(String tokenType, String accessToken, String refreshToken, long expiresIn,
                       long refreshExpiresIn, UserSummary user) {
        @Override
        public String toString() {
            return "LoginResult[userId=" + user.userId() + "]";
        }
    }

    record UserSummary(long userId, long schoolId, String stid, int role, boolean mustChangePassword) {
        static UserSummary from(Account account) {
            return new UserSummary(account.userId(), account.schoolId(), account.stid(), account.role(),
                    account.mustChangePassword());
        }
    }
}
