package com.sentiexception.statistics.service;
import com.sentiexception.statistics.component.RequestMetrics;
import com.sentiexception.statistics.component.StatisticsIo;
import com.sentiexception.statistics.domain.vo.*;
import java.lang.management.ManagementFactory;
import java.time.Duration;
import javax.sql.DataSource;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class RuntimeStatisticsService {
    private final DataSource dataSource;
    private final StringRedisTemplate redis;
    private final RequestMetrics requests;
    private final StatisticsIo io;
    private RuntimeVO cached;

    public synchronized RuntimeVO snapshot() {
        StatisticsAccess.requireSuperAdmin();
        long now = System.currentTimeMillis();
        if (cached != null && now - cached.collectedAtMs() < 5_000) return cached;
        String mysql = io.call(() -> {
            try (var connection = dataSource.getConnection(); var statement = connection.createStatement()) {
                statement.setQueryTimeout(1);
                try (var result = statement.executeQuery("SELECT 1")) {
                    return result.next() && result.getInt(1)==1 ? "UP" : "DOWN";
                }
            } catch (Exception failure) { return "DOWN"; }
        }, Duration.ofSeconds(1), "TIMEOUT");
        long mysqlAt = System.currentTimeMillis();
        String redisStatus = io.call(() -> {
            try (var connection = redis.getConnectionFactory().getConnection()) {
                return "PONG".equals(connection.ping()) ? "UP" : "DOWN";
            } catch (Exception failure) { return "DOWN"; }
        }, Duration.ofSeconds(1), "TIMEOUT");
        long redisAt = System.currentTimeMillis();
        var runtime = ManagementFactory.getRuntimeMXBean();
        var heap = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();
        Double cpu = null;
        if (ManagementFactory.getOperatingSystemMXBean() instanceof com.sun.management.OperatingSystemMXBean os) {
            double value = os.getProcessCpuLoad();
            if (Double.isFinite(value) && value >= 0 && value <= 1) cpu = value;
        }
        long collectedAt = System.currentTimeMillis();
        cached = new RuntimeVO(collectedAt, runtime.getStartTime(), runtime.getUptime(),
                heap.getUsed(), heap.getCommitted(), heap.getMax(), cpu,
                new DependencyStatusVO(mysql, mysqlAt), new DependencyStatusVO(redisStatus, redisAt),
                requests.snapshot(collectedAt));
        return cached;
    }
}
