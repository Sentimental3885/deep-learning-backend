package com.sentiexception.statistics.component;
import com.sentiexception.statistics.domain.vo.*;
import java.util.ArrayList;
import org.springframework.stereotype.Component;

/** One bucket per minute, bounded to the current and previous 59 minutes of this instance. */
@Component
public class RequestMetrics {
    private static final int MINUTES = 60;
    private final Bucket[] buckets = new Bucket[MINUTES];
    private final long startedAtMs = System.currentTimeMillis();

    public synchronized void record(long completedAtMs, long durationNanos, int status) {
        long minute = Math.floorDiv(completedAtMs, 60_000);
        int index = Math.floorMod(minute, MINUTES);
        Bucket b = buckets[index];
        if (b != null && b.minute > minute) return;
        if (b == null || b.minute != minute) buckets[index] = b = new Bucket(minute);
        b.requests++;
        if (status >= 400 && status < 500) b.clientErrors++;
        if (status >= 500) b.serverErrors++;
        b.durationMs += Math.max(0, durationNanos) / 1_000_000.0;
    }

    public synchronized RequestMetricsVO snapshot(long now) {
        long last = Math.floorDiv(now, 60_000);
        long first = Math.max(last - MINUTES + 1, Math.floorDiv(startedAtMs, 60_000));
        long requests=0, clientErrors=0, serverErrors=0;
        double duration=0;
        var points = new ArrayList<RequestMinuteVO>();
        for (long minute=first; minute<=last; minute++) {
            Bucket b = buckets[Math.floorMod(minute, MINUTES)];
            if (b == null || b.minute != minute) b = new Bucket(minute);
            requests += b.requests; clientErrors += b.clientErrors; serverErrors += b.serverErrors; duration += b.durationMs;
            points.add(new RequestMinuteVO(minute*60_000, b.requests, b.clientErrors, b.serverErrors,
                    b.requests == 0 ? 0 : b.durationMs/b.requests));
        }
        return new RequestMetricsVO(Math.max(startedAtMs, first*60_000), now, requests, clientErrors, serverErrors,
                requests == 0 ? 0 : (clientErrors+serverErrors)/(double)requests,
                requests == 0 ? 0 : duration/requests, java.util.List.copyOf(points));
    }

    private static final class Bucket {
        private final long minute;
        private long requests, clientErrors, serverErrors;
        private double durationMs;
        private Bucket(long minute) { this.minute=minute; }
    }
}
