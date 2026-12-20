package com.sentiexception.statistics.component;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.util.concurrent.atomic.AtomicBoolean;
import lombok.RequiredArgsConstructor;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 20)
@RequiredArgsConstructor
public class RequestMetricsFilter extends OncePerRequestFilter {
    private final RequestMetrics metrics;

    @Override protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        return !path.startsWith("/api/") || path.equals("/api/admin/dashboard/runtime");
    }

    @Override protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                               FilterChain chain) throws ServletException, IOException {
        long start = System.nanoTime();
        AtomicBoolean recorded = new AtomicBoolean();
        java.util.function.IntConsumer finish = status -> {
            if (recorded.compareAndSet(false, true)) {
                metrics.record(System.currentTimeMillis(), System.nanoTime()-start, status);
            }
        };
        try {
            chain.doFilter(request,response);
        } catch (IOException | ServletException | RuntimeException failure) {
            finish.accept(500);
            throw failure;
        } finally {
            if (!request.isAsyncStarted()) {
                finish.accept(response.getStatus());
            } else {
                AsyncListener listener = new AsyncListener() {
                    @Override public void onComplete(AsyncEvent event) { finish.accept(response.getStatus()); }
                    @Override public void onTimeout(AsyncEvent event) { finish.accept(503); }
                    @Override public void onError(AsyncEvent event) { finish.accept(500); }
                    @Override public void onStartAsync(AsyncEvent event) { event.getAsyncContext().addListener(this); }
                };
                try {
                    request.getAsyncContext().addListener(listener);
                } catch (IllegalStateException alreadyCompleted) {
                    finish.accept(response.getStatus());
                }
            }
        }
    }
}
