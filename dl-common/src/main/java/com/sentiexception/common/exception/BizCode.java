package com.sentiexception.common.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum BizCode {

    OK(0, "cga", 200),

    INVALID_REQUEST(40000, "请求参数无效", 400),
    METHOD_NOT_ALLOWED(40500, "请求方法不支持", 405),
    PAYLOAD_TOO_LARGE(41300, "请求体过大", 413),
    UNSUPPORTED_MEDIA_TYPE(41500, "请求内容类型不支持", 415),
    INTERNAL_SERVER_ERROR(50000, "服务器内部错误，请稍后重试", 500),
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
    EMAIL_CODE_INVALID(40020, "验证码无效或已过期", 400),
    EMAIL_CODE_LIMITED(42901, "验证码发送过于频繁，请稍后重试", 429),
    EMAIL_CODE_UNAVAILABLE(50305, "邮箱验证暂不可用", 503),
    EMAIL_ALREADY_BOUND(40940, "已绑定邮箱，请使用换绑流程", 409),
    EMAIL_NOT_BOUND(40941, "请先绑定邮箱", 409),
    EMAIL_IN_USE(40942, "该邮箱在本校已被使用", 409),
    EMAIL_UNCHANGED(40021, "新邮箱不能与原邮箱相同", 400),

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

    AI_CONVERSATION_NOT_FOUND(40404, "会话不存在或不可访问", 404),
    AI_MESSAGE_PENDING(40908, "会话正在生成回复，请稍后重试", 409),
    AI_MESSAGE_CONFLICT(40909, "相同的消息标识已用于其他内容", 409),
    AI_UPSTREAM_ERROR(50200, "DeepSeek 暂时无法生成回复", 502),
    AI_NOT_CONFIGURED(50302, "AI 助手尚未配置", 503),
    AI_UPSTREAM_RATE_LIMITED(50303, "DeepSeek 当前繁忙，请稍后重试", 503),
    AI_UPSTREAM_TIMEOUT(50400, "DeepSeek 回复超时，请重试", 504),
    RESOURCE_NOT_FOUND(40405, "资源不存在或不可访问", 404),
    BUSINESS_CONFLICT(40910, "业务记录已存在或状态不允许此操作", 409),
    JOIN_CODE_INVALID(40002, "课程码无效", 400),
    JOIN_CODE_INACTIVE(40911, "课程码未启用或已过期", 409),
    SUBMISSION_CLOSED(40912, "作业已截止或不可提交", 409),

    ;

    private final Integer code;
    private final String msg;
    private final Integer httpStatus;
}
