package com.sentiexception.common.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum BizCode {

    OK(0, "cga", 200),

    FILE_UPLOAD_INVALID_REQUEST(40001, "文件上传参数无效", 400),
    FILE_UPLOAD_SESSION_INVALID(40401, "无效的上传会话 ID", 404),
    FILE_UPLOAD_CONFIRMING(40901, "文件上传确认处理中", 409),
    FILE_UPLOAD_FAILED(40902, "文件上传已失败或取消", 409),
    FILE_UPLOAD_ALREADY_COMPLETED(40903, "文件上传已成功", 409),
    FILE_ASSET_UNAVAILABLE(40904, "文件资产不可用", 409),
    FILE_UPLOAD_DELETED(41001, "上传记录已删除", 410),
    FILE_UPLOAD_INVALID_OBJECT(42201, "上传对象缺失或与声明不一致", 422),



    ;

    private final Integer code;
    private final String msg;
    private final Integer httpStatus;
}
