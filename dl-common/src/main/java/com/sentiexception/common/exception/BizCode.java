package com.sentiexception.common.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum BizCode {

    OK(0, "cga", 200),



    ;

    private final Integer code;
    private final String msg;
    private final Integer httpStatus;
}
