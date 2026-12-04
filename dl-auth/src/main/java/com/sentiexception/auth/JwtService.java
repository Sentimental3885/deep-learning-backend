package com.sentiexception.auth;

import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Date;
import java.util.UUID;

@Component
class JwtService {
    private final AuthProperties config;
    private final Clock clock;
    private final SecretKey key;
    private final JwtParser parser;

    JwtService(AuthProperties config, Clock clock) {
        this.config = config;
        this.clock = clock;
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(config.jwtSecret() == null ? "" : config.jwtSecret());
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("DL_AUTH_JWT_SECRET must be a Base64-encoded key");
        }
        if (bytes.length < 32) {
            throw new IllegalArgumentException("DL_AUTH_JWT_SECRET must decode to at least 32 bytes");
        }
        this.key = new SecretKeySpec(bytes, "HmacSHA256");
        this.parser = Jwts.parser()
                .sig().clear().add(Jwts.SIG.HS256).and()
                .verifyWith(key)
                .clock(() -> Date.from(clock.instant()))
                .build();
    }

    AccessToken issue(AuthSession session, Instant now) {
        Instant expires = now.plus(config.accessTokenTtl()).truncatedTo(ChronoUnit.SECONDS);
        if (expires.isAfter(session.expiresAt())) {
            expires = session.expiresAt();
        }
        if (!expires.isAfter(now)) {
            throw new BizException(BizCode.SESSION_EXPIRED);
        }
        String token = Jwts.builder()
                .subject(Long.toString(session.userId()))
                .claim("sid", session.id())
                .claim("token_use", "access")
                .issuer(config.issuer())
                .audience().add(config.audience()).and()
                .issuedAt(Date.from(now))
                .expiration(Date.from(expires))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
        return new AccessToken(token, expires);
    }

    Identity verify(String token) {
        try {
            return identity(parser.parseSignedClaims(token).getPayload());
        } catch (ExpiredJwtException exception) {
            identity(exception.getClaims());
            throw new BizException(BizCode.ACCESS_TOKEN_EXPIRED);
        } catch (JwtException | IllegalArgumentException exception) {
            throw new BizException(BizCode.ACCESS_TOKEN_INVALID);
        }
    }

    private Identity identity(Claims claims) {
        try {
            String sid = claims.get("sid", String.class);
            long userId = Long.parseLong(claims.getSubject());
            Date issuedAt = claims.getIssuedAt();
            Date expiresAt = claims.getExpiration();
            if (sid == null || !UUID.fromString(sid).toString().equals(sid) || userId <= 0
                    || !"access".equals(claims.get("token_use", String.class))
                    || !config.issuer().equals(claims.getIssuer())
                    || claims.getAudience() == null || !claims.getAudience().contains(config.audience())
                    || issuedAt == null || expiresAt == null || !expiresAt.after(issuedAt)
                    || issuedAt.toInstant().isAfter(clock.instant())) {
                throw new BizException(BizCode.ACCESS_TOKEN_INVALID);
            }
            return new Identity(userId, sid);
        } catch (JwtException | IllegalArgumentException exception) {
            throw new BizException(BizCode.ACCESS_TOKEN_INVALID);
        }
    }

    record Identity(long userId, String sessionId) {
    }

    record AccessToken(String value, Instant expiresAt) {
        @Override
        public String toString() {
            return "AccessToken[expiresAt=" + expiresAt + "]";
        }
    }
}
