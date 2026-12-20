package com.sentiexception.system.component;

import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.mindrot.jbcrypt.BCrypt;
import org.springframework.stereotype.Component;

@Component
public class AccountPasswords {
    private final String placeholder = BCrypt.hashpw(UUID.randomUUID().toString(), BCrypt.gensalt());

    public boolean matches(String password, String hash) {
        validate(password);
        return BCrypt.checkpw(password, hash == null ? placeholder : hash);
    }

    public String encode(String password) {
        validateNew(password);
        return BCrypt.hashpw(password, BCrypt.gensalt());
    }

    public void validateNew(String password) {
        validate(password);
        if (password.codePointCount(0, password.length()) < 12) {
            throw new BizException(BizCode.INVALID_REQUEST, "新密码至少需要 12 个字符");
        }
    }

    private static void validate(String password) {
        if (password == null || password.isBlank() || password.length() > 72
                || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new BizException(BizCode.INVALID_REQUEST, "密码不能为空且 UTF-8 长度不得超过 72 字节");
        }
    }
}
