package com.sentiexception.statistics.component;
import java.time.Duration;
import java.util.concurrent.*;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.stereotype.Component;

/** Bounded workers prevent a stuck dependency from exhausting request threads or accumulating jobs. */
@Component
public class StatisticsIo implements DisposableBean {
    private final ThreadPoolExecutor executor = new ThreadPoolExecutor(0, 4, 30, TimeUnit.SECONDS,
            new SynchronousQueue<>(), runnable -> {
                Thread thread = new Thread(runnable, "statistics-io");
                thread.setDaemon(true);
                return thread;
            }, new ThreadPoolExecutor.AbortPolicy());

    public <T> T call(Callable<T> operation, Duration timeout, T fallback) {
        Future<T> future;
        try {
            future = executor.submit(operation);
        } catch (RejectedExecutionException unavailable) {
            return fallback;
        }
        try {
            return future.get(timeout.toMillis(), TimeUnit.MILLISECONDS);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            future.cancel(true);
            return fallback;
        } catch (ExecutionException | TimeoutException failure) {
            future.cancel(true);
            return fallback;
        }
    }

    @Override public void destroy() { executor.shutdownNow(); }
}
