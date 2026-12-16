package com.sentiexception.auth.domain.vo;

public record TokenPairVO(String tokenType, String accessToken, String refreshToken, long expiresIn, long refreshExpiresIn) {
    @Override
    public String toString() {
        return "TokenPairVO[expiresIn=" + expiresIn + ", refreshExpiresIn=" + refreshExpiresIn + "]";
    }
}
