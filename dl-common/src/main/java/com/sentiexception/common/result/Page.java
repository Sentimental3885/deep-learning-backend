package com.sentiexception.common.result;

import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;

import java.util.List;

public record Page<T>(List<T> items, long total, int page, int size) {
    public static long offset(int page, int size) {
        if (page < 1 || size < 1 || size > 100) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        return (page - 1L) * size;
    }
}
