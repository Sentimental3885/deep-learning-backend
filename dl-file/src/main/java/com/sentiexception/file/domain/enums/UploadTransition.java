package com.sentiexception.file.domain.enums;

public enum UploadTransition {
    INVALID, ACCEPTED, SUCCESS, FAILED, CONFIRMING;

    public static UploadTransition from(Long result) {
        if (result == null) {
            throw new IllegalStateException("文件上传会话操作未返回结果");
        }
        return switch (result.intValue()) {
            case -1 -> INVALID;
            case 0 -> ACCEPTED;
            case 1 -> SUCCESS;
            case 2 -> FAILED;
            case 3 -> CONFIRMING;
            default -> throw new IllegalStateException("未知的文件上传会话状态 " + result);
        };
    }
}
