package com.sentiexception.auth.domain.vo;

public record EmailSecurityVO(boolean emailBound, String maskedEmail) {
    public static EmailSecurityVO from(String email) {
        if (email == null) {
            return new EmailSecurityVO(false, null);
        }
        int at = email.lastIndexOf('@');
        String prefix = at > 1 ? email.substring(0, 1) : "";
        return new EmailSecurityVO(true, prefix + "***" + email.substring(at));
    }
}
