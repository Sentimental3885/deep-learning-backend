package com.sentiexception.auth.domain.vo;

public record LoginVO(String tokenType, String accessToken, String refreshToken, long expiresIn,
                      long refreshExpiresIn, UserSummaryVO user) {
    @Override
    public String toString() {
        return "LoginVO[userId=" + user.userId() + "]";
    }
}
