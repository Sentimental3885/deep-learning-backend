package com.sentiexception.framework.handler;

import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.common.result.Result;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@Slf4j
@RestControllerAdvice
class ApiExceptionHandler {
    @ExceptionHandler(BizException.class)
    ResponseEntity<Result<Void>> business(BizException exception, HttpServletRequest request) {
        BizCode code = exception.getBizCode();
        log.warn("业务异常 | {} {} | code={} msg={}", request.getMethod(), request.getRequestURI(),
                code.getCode(), exception.getMessage());
        var response = ResponseEntity.status(code.getHttpStatus());
        if (code.getHttpStatus() == 401 && code != BizCode.LOGIN_FAILED) {
            response.header(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        }
        return response.body(Result.error(code, exception.getMessage()));
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    ResponseEntity<Result<Void>> invalidRequest(Exception exception, HttpServletRequest request) {
        return requestError(BizCode.INVALID_REQUEST, HttpHeaders.EMPTY, exception, request);
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<Result<Void>> handleException(Exception exception, HttpServletRequest request) throws Exception {
        // 保留 MVC 已判定的状态码和 Allow 等响应头。
        if (exception instanceof ErrorResponse error && error.getStatusCode().value() != 500) {
            BizCode code = switch (error.getStatusCode().value()) {
                case 400 -> BizCode.INVALID_REQUEST;
                case 404 -> BizCode.RESOURCE_NOT_FOUND;
                case 405 -> BizCode.METHOD_NOT_ALLOWED;
                case 413 -> BizCode.PAYLOAD_TOO_LARGE;
                case 415 -> BizCode.UNSUPPORTED_MEDIA_TYPE;
                default -> throw exception;
            };
            return requestError(code, error.getHeaders(), exception, request);
        }
        log.error("系统异常 | {} {} | code={}", request.getMethod(), request.getRequestURI(),
                BizCode.INTERNAL_SERVER_ERROR.getCode(), exception);
        return ResponseEntity.internalServerError().body(Result.error(BizCode.INTERNAL_SERVER_ERROR));
    }

    private ResponseEntity<Result<Void>> requestError(BizCode code, HttpHeaders headers, Exception exception,
                                                     HttpServletRequest request) {
        log.warn("请求异常 | {} {} | code={} ex={}", request.getMethod(), request.getRequestURI(),
                code.getCode(), exception.getClass().getSimpleName());
        return ResponseEntity.status(code.getHttpStatus()).headers(headers).body(Result.error(code));
    }
}
