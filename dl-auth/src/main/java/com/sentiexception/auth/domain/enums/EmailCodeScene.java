package com.sentiexception.auth.domain.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum EmailCodeScene {
    REGISTER("注册账号"),
    RESET_PASSWORD("重置密码"),
    BIND_EMAIL("绑定邮箱"),
    CHANGE_EMAIL_OLD("验证原邮箱"),
    CHANGE_EMAIL_NEW("确认新邮箱");

    private final String label;
}
