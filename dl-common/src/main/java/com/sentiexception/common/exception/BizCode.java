package com.sentiexception.common.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum BizCode {

    OK(0, "cga", 200),

    INVALID_REQUEST(40000, "请求参数无效", 400),
    AUTH_REQUIRED(40100, "请提供有效的登录凭证", 401),
    LOGIN_FAILED(40101, "学校、学工号或密码无效", 401),
    ACCESS_TOKEN_INVALID(40102, "访问令牌无效", 401),
    ACCESS_TOKEN_EXPIRED(40103, "访问令牌已过期", 401),
    REFRESH_TOKEN_INVALID(40104, "刷新令牌无效", 401),
    SESSION_EXPIRED(40105, "登录会话已失效", 401),
    FORBIDDEN(40300, "无权执行此操作", 403),
    PASSWORD_CHANGE_REQUIRED(40301, "请先修改初始密码", 403),
    ACCOUNT_NOT_FOUND(40403, "账号不存在或不可访问", 404),
    ACCOUNT_EXISTS(40906, "该学校下的学工号已存在", 409),
    ACCOUNT_CHANGED(40907, "账号状态已变化，请重试", 409),
    LOGIN_RATE_LIMITED(42900, "登录尝试过于频繁，请稍后重试", 429),
    AUTH_UNAVAILABLE(50300, "身份认证暂不可用", 503),

    FILE_UPLOAD_INVALID_REQUEST(40001, "文件上传参数无效", 400),
    FILE_UPLOAD_SESSION_INVALID(40401, "无效的上传会话 ID", 404),
    FILE_NOT_FOUND(40402, "文件不存在或不可访问", 404),
    FILE_UPLOAD_CONFIRMING(40901, "文件上传确认处理中", 409),
    FILE_UPLOAD_FAILED(40902, "文件上传已失败或取消", 409),
    FILE_UPLOAD_ALREADY_COMPLETED(40903, "文件上传已成功", 409),
    FILE_ASSET_UNAVAILABLE(40904, "文件资产不可用", 409),
    FILE_ALREADY_CONFIRMED(40905, "文件已被业务引用", 409),
    FILE_UPLOAD_DELETED(41001, "上传记录已删除", 410),
    FILE_UPLOAD_INVALID_OBJECT(42201, "上传对象缺失或与声明不一致", 422),
    FILE_STORAGE_UNAVAILABLE(50301, "文件存储暂不可用", 503),



    ;

    private final Integer code;
    private final String msg;
    private final Integer httpStatus;
}
