package com.sentiexception.framework.interceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.servlet.DispatcherServlet;
import org.springframework.web.servlet.HandlerInterceptor;

@Slf4j
public final class LogInterceptor implements HandlerInterceptor {
    private static final String START_NANOS = LogInterceptor.class.getName() + ".startNanos";

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (request.getAttribute(START_NANOS) == null) {
            request.setAttribute(START_NANOS, System.nanoTime());
        }
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        if (!(request.getAttribute(START_NANOS) instanceof Long start)) {
            return;
        }
        double costMs = (System.nanoTime() - start) / 1_000_000.0;
        Object userId = request.getAttribute(AuthInterceptor.USER_ID_ATTRIBUTE);
        // MVC 已处理的异常不会通过 afterCompletion 的 ex 参数传入。
        if (ex == null && request.getAttribute(DispatcherServlet.EXCEPTION_ATTRIBUTE) instanceof Exception resolved) {
            ex = resolved;
        }
        log.info("处理请求 | 请求接口：{} {} | httpStatus={} userId={} costMs={} ex={}",
                request.getMethod(), request.getRequestURI(), response.getStatus(),
                userId == null ? "N/A" : userId, costMs, ex == null ? null : ex.getClass().getSimpleName());
    }
}
