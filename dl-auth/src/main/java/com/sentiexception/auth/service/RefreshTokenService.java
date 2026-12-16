package com.sentiexception.auth.service;

import com.sentiexception.auth.domain.model.RefreshCredential;
import com.sentiexception.auth.domain.model.RefreshToken;
import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

@Component
public class RefreshTokenService {
    private static final Pattern FORMAT = Pattern.compile("rt1\\.([0-9a-f-]{36})\\.([A-Za-z0-9_-]{43})");
    private final SecureRandom random = new SecureRandom();

    public RefreshToken issue(String sessionId) {
        byte[] secret = new byte[32];
        random.nextBytes(secret);
        String encoded = Base64.getUrlEncoder().withoutPadding().encodeToString(secret);
        return new RefreshToken("rt1." + sessionId + "." + encoded, hash(encoded));
    }

    public RefreshCredential parse(String token) {
        var match = FORMAT.matcher(token);
        if (match.matches() && canonicalId(match.group(1))) {
            return new RefreshCredential(match.group(1), hash(match.group(2)));
        }
        throw new BizException(BizCode.REFRESH_TOKEN_INVALID);
    }

    private static boolean canonicalId(String value) {
        try {
            return UUID.fromString(value).toString().equals(value);
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    public static String hash(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 unavailable", exception);
        }
    }
}
