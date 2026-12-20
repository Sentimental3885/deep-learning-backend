package com.sentiexception.boot;
import com.sentiexception.common.auth.Role;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.framework.context.*;
import com.sentiexception.statistics.component.*;
import com.sentiexception.statistics.service.RuntimeStatisticsService;
import jakarta.servlet.*;
import java.sql.SQLException;
import java.time.Duration;
import javax.sql.DataSource;
import org.junit.jupiter.api.*;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.mock.web.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DashboardRuntimeTests {
    @AfterEach void clear() { CurrentUser.clear(); }

    @Test void calculatesWeightedLatencyAndExpiresOldBuckets() {
        RequestMetrics metrics=new RequestMetrics();
        long now=System.currentTimeMillis();
        metrics.record(now,10_000_000,200);
        metrics.record(now,30_000_000,404);
        metrics.record(now,50_000_000,503);
        var snapshot=metrics.snapshot(now);
        assertEquals(3,snapshot.requestCount());
        assertEquals(1,snapshot.clientErrorCount());
        assertEquals(1,snapshot.serverErrorCount());
        assertEquals(2.0/3,snapshot.errorRate(),0.0001);
        assertEquals(30,snapshot.averageDurationMs(),0.0001);
        assertEquals(0,metrics.snapshot(now+61*60_000).requestCount());
        assertEquals(60,metrics.snapshot(now+61*60_000).minutes().size());
    }

    @Test void asyncCompletionCountsOnceAndRuntimePollingIsExcluded() throws Exception {
        RequestMetrics metrics=new RequestMetrics();
        RequestMetricsFilter filter=new RequestMetricsFilter(metrics);
        MockHttpServletRequest request=new MockHttpServletRequest("GET","/api/ai/test");
        request.setAsyncSupported(true);
        MockHttpServletResponse response=new MockHttpServletResponse();
        filter.doFilter(request,response,(req,res)->req.startAsync(req,res));
        assertEquals(0,metrics.snapshot(System.currentTimeMillis()).requestCount());
        MockAsyncContext context=(MockAsyncContext)request.getAsyncContext();
        context.complete();
        assertEquals(1,metrics.snapshot(System.currentTimeMillis()).requestCount());
        filter.doFilter(new MockHttpServletRequest("GET","/api/admin/dashboard/runtime"),new MockHttpServletResponse(),(req,res)->{});
        assertEquals(1,metrics.snapshot(System.currentTimeMillis()).requestCount());
    }

    @Test void asyncTimeoutFollowedByCompletionDoesNotDoubleCount() throws Exception {
        RequestMetrics metrics=new RequestMetrics();
        RequestMetricsFilter filter=new RequestMetricsFilter(metrics);
        MockHttpServletRequest request=new MockHttpServletRequest("GET","/api/ai/test");
        request.setAsyncSupported(true);
        filter.doFilter(request,new MockHttpServletResponse(),(req,res)->req.startAsync(req,res));
        MockAsyncContext context=(MockAsyncContext)request.getAsyncContext();
        for(AsyncListener listener:context.getListeners()) listener.onTimeout(new AsyncEvent(context));
        context.complete();
        var snapshot=metrics.snapshot(System.currentTimeMillis());
        assertEquals(1,snapshot.requestCount());
        assertEquals(1,snapshot.serverErrorCount());
    }

    @Test void dependencyFailuresLeaveRuntimeAvailableAndCachedDataStillNeedsAuthorization() throws Exception {
        StatisticsIo io=new StatisticsIo();
        try {
            DataSource source=mock(DataSource.class);
            when(source.getConnection()).thenThrow(new SQLException("private connection details"));
            RuntimeStatisticsService runtime=new RuntimeStatisticsService(source,mock(StringRedisTemplate.class),new RequestMetrics(),io);
            CurrentUser.set(new LoginPrincipal(1,1,Role.SUPER_ADMIN,"s",1,false));
            var result=runtime.snapshot();
            assertEquals("DOWN",result.mysql().status());
            assertEquals("DOWN",result.redis().status());
            assertTrue(result.heapUsedBytes()>0);
            CurrentUser.set(new LoginPrincipal(1,1,Role.STUDENT,"s",1,false));
            assertThrows(BizException.class,runtime::snapshot);
        } finally { io.destroy(); }
    }

    @Test void dependencyDeadlineBoundsWaiting() {
        StatisticsIo io=new StatisticsIo();
        try {
            assertTimeout(Duration.ofSeconds(1),()->{
                String result=io.call(()->{Thread.sleep(5000);return "UP";},Duration.ofMillis(30),"TIMEOUT");
                assertEquals("TIMEOUT",result);
            });
        } finally { io.destroy(); }
    }
}
