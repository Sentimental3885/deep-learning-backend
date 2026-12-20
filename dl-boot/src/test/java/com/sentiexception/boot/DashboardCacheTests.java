package com.sentiexception.boot;
import com.sentiexception.statistics.component.*;
import com.sentiexception.statistics.domain.vo.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.*;
import org.springframework.data.redis.core.*;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.json.JsonMapper;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class DashboardCacheTests {
    private final StatisticsIo io=new StatisticsIo();
    private final StringRedisTemplate redis=mock(StringRedisTemplate.class);
    @SuppressWarnings("unchecked")
    private final ValueOperations<String,String> ops=mock(ValueOperations.class);
    private final JsonMapper json=JsonMapper.builder().build();
    private final Map<String,String> saved=new ConcurrentHashMap<>();
    @BeforeEach void setup() {
        when(redis.opsForValue()).thenReturn(ops);
        when(ops.get(anyString())).thenAnswer(call->saved.get(call.getArgument(0)));
        doAnswer(call->{saved.put(call.getArgument(0),call.getArgument(1));return null;})
            .when(ops).set(anyString(),anyString(),any(Duration.class));
    }
    @AfterEach void close(){io.destroy();}
    private StatisticsCache cache() {
        var cache=new StatisticsCache(redis,json,io);
        ReflectionTestUtils.setField(cache,"enabled",true);
        return cache;
    }
    private static TrendsVO sample() {
        return new TrendsVO(123,null,"Asia/Shanghai",LocalDate.of(2025,1,1),LocalDate.of(2025,1,1),
                List.of(new TrendPointVO(LocalDate.of(2025,1,1),3,2,1,4)));
    }
    @Test void roundTripsTypedDatesAndListsAcrossCacheInstancesAndKeepsScopesSeparate() {
        var first=cache();
        var value=first.get("trends:null:2025-01-01",TrendsVO.class,DashboardCacheTests::sample);
        assertEquals(sample(),value);
        assertEquals(value,cache().get("trends:null:2025-01-01",TrendsVO.class,()->{throw new AssertionError("must use Redis");}));
        AtomicInteger loads=new AtomicInteger();
        first.get("trends:2:2025-01-01",TrendsVO.class,()->{loads.incrementAndGet();return sample();});
        first.get("trends:2:2025-01-01",TrendsVO.class,()->{throw new AssertionError("must use local cache");});
        assertEquals(1,loads.get());
    }
    @Test void expiredOrCorruptRedisEntriesAreRebuilt() {
        saved.put("dl:statistics:v1:expired","{\"expiresAt\":1,\"value\":{}}");
        saved.put("dl:statistics:v1:corrupt","not-json");
        AtomicInteger loads=new AtomicInteger();
        var cache=cache();
        for(String key:List.of("expired","corrupt")) {
            assertEquals(sample(),cache.get(key,TrendsVO.class,()->{loads.incrementAndGet();return sample();}));
        }
        assertEquals(2,loads.get());
    }
    @Test void redisFailureFallsBackToLoaderAndThenLocalCache() {
        when(ops.get(anyString())).thenThrow(new IllegalStateException("unavailable"));
        AtomicInteger loads=new AtomicInteger();
        var cache=cache();
        assertEquals(sample(),cache.get("fallback",TrendsVO.class,()->{loads.incrementAndGet();return sample();}));
        assertEquals(sample(),cache.get("fallback",TrendsVO.class,()->{throw new AssertionError("must use fallback cache");}));
        assertEquals(1,loads.get());
    }
}
