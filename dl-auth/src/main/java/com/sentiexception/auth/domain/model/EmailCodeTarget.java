package com.sentiexception.auth.domain.model;

import com.sentiexception.auth.domain.enums.EmailCodeScene;
import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;
import java.util.Locale;

/** 注册使用邀请 ID，其余场景使用用户 ID。ID、学校和版本由服务端确定。 */
public record EmailCodeTarget(EmailCodeScene scene, long schoolId, long subjectId, long version, String email,
                              String sessionId) {
    public EmailCodeTarget(EmailCodeScene scene, long schoolId, long subjectId, long version, String email) {
        this(scene, schoolId, subjectId, version, email, "");
    }

    public EmailCodeTarget {
        if (scene == null || schoolId <= 0 || subjectId <= 0 || version < 0 || sessionId == null) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        email = normalizeEmail(email);
    }

    public static String normalizeEmail(String email) {
        if (email == null || email.length() > 254 || email.chars().anyMatch(Character::isISOControl)) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        email = email.strip().toLowerCase(Locale.ROOT);
        try {
            var address = new InternetAddress(email, true);
            if (!email.equals(address.getAddress()) || address.isGroup()) {
                throw new AddressException();
            }
            address.validate();
        } catch (AddressException ex) {
            throw new BizException(BizCode.INVALID_REQUEST, "邮箱格式无效");
        }
        return email;
    }

    @Override
    public String toString() {
        return "EmailCodeTarget[scene=" + scene + "]";
    }
}
