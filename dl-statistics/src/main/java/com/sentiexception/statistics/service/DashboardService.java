package com.sentiexception.statistics.service;

import com.sentiexception.academic.service.AcademicStatisticsService;
import com.sentiexception.ai.service.AiStatisticsService;
import com.sentiexception.assignment.service.AssignmentStatisticsService;
import com.sentiexception.common.domain.query.*;
import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.common.result.Page;
import com.sentiexception.file.service.FileStatisticsService;
import com.sentiexception.statistics.component.StatisticsCache;
import com.sentiexception.statistics.domain.vo.*;
import com.sentiexception.system.service.SystemStatisticsService;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class DashboardService {
    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    private final SystemStatisticsService system;
    private final AcademicStatisticsService academic;
    private final AssignmentStatisticsService assignment;
    private final FileStatisticsService files;
    private final AiStatisticsService ai;
    private final StatisticsCache cache;
    // DATETIME has no timezone. Configure the offset used when existing user timestamps were written.
    @Value("${dl.statistics.user-time-offset:+08:00}") private String userTimeOffset;

    public OverviewVO overview(Long schoolId) {
        validateScope(schoolId);
        return cache.get("overview:" + schoolId, OverviewVO.class, () -> {
            long now = System.currentTimeMillis();
            var s = values(system.summary(schoolId));
            var a = values(academic.summary(schoolId));
            var w = values(assignment.summary(schoolId));
            var f = values(files.summary(schoolId));
            return new OverviewVO(now, schoolId, count(s,"schoolCount"), count(s,"userCount"),
                    count(a,"courseCount"), count(a,"offeringCount"), count(w,"assignmentCount"),
                    count(w,"submissionCount"), count(f,"storageBytes"));
        });
    }

    public TrendsVO trends(Long schoolId, LocalDate start, LocalDate end) {
        validateScope(schoolId);
        LocalDate today = LocalDate.now(ZONE);
        if (start == null && end == null) {
            end = today;
            start = end.minusDays(6);
        } else if (start == null || end == null) {
            throw new BizException(BizCode.INVALID_REQUEST, "startDate and endDate must be provided together");
        }
        long days = ChronoUnit.DAYS.between(start, end) + 1;
        if (days < 1 || days > 90 || end.isAfter(today) || start.isBefore(LocalDate.of(1970,1,1))) {
            throw new BizException(BizCode.INVALID_REQUEST, "Date range must contain 1-90 days and not extend into the future");
        }
        final LocalDate from = start, to = end;
        return cache.get("trends:" + schoolId + ":" + from + ":" + to, TrendsVO.class, () -> {
            long now = System.currentTimeMillis();
            long fromMs = from.atStartOfDay(ZONE).toInstant().toEpochMilli();
            long toMs = to.plusDays(1).atStartOfDay(ZONE).toInstant().toEpochMilli();
            Map<Long, Map<String, Long>> grouped = new HashMap<>();
            ZoneOffset storedOffset = ZoneOffset.of(userTimeOffset);
            Stream.of(system.trends(schoolId,
                            from.atStartOfDay(ZONE).withZoneSameInstant(storedOffset).toLocalDateTime(),
                            to.plusDays(1).atStartOfDay(ZONE).withZoneSameInstant(storedOffset).toLocalDateTime()),
                    assignment.trends(schoolId, fromMs, toMs), ai.trends(schoolId, fromMs, toMs))
                    .flatMap(List::stream).forEach(row ->
                        grouped.computeIfAbsent(row.dayIndex(), ignored -> new HashMap<>()).put(row.metric(), row.count()));
            List<TrendPointVO> points = new ArrayList<>();
            for (long i = 0; i < days; i++) {
                var row = grouped.getOrDefault(i, Map.of());
                points.add(new TrendPointVO(from.plusDays(i), count(row,"newUsers"),
                        count(row,"publishedAssignments"), count(row,"submissions"), count(row,"aiTurns")));
            }
            return new TrendsVO(now, schoolId, ZONE.getId(), from, to, List.copyOf(points));
        });
    }

    public DistributionVO distributions(Long schoolId) {
        validateScope(schoolId);
        return cache.get("distributions:" + schoolId, DistributionVO.class, () -> {
            long now = System.currentTimeMillis();
            var s = values(system.summary(schoolId));
            var w = values(assignment.summary(schoolId));
            return new DistributionVO(now, schoolId,
                    buckets(s, "SUPER_ADMIN","role0", "SCHOOL_ADMIN","role1", "TEACHER","role2", "STUDENT","role3"),
                    buckets(s, "NORMAL","status0", "DISABLED","status1"),
                    buckets(w, "INDIVIDUAL","assignmentINDIVIDUAL", "GROUP","assignmentGROUP"),
                    buckets(w, "INDIVIDUAL","submissionINDIVIDUAL", "GROUP","submissionGROUP"),
                    buckets(w, "UNGRADED","ungraded", "GRADED_UNPUBLISHED","gradedUnpublished", "PUBLISHED","gradePublished"));
        });
    }

    public SchoolsVO schools(int page, int size, String sortBy) {
        StatisticsAccess.requireSuperAdmin();
        long offset = Page.offset(page, size);
        if (!Set.of("userCount","offeringCount","assignmentCount","submissionCount").contains(sortBy)) {
            throw new BizException(BizCode.INVALID_REQUEST, "Unsupported sortBy");
        }
        // Cache only one aggregate row per school, not raw business entities or each pagination combination.
        var all = cache.get("schools:" + sortBy, SchoolsVO.class, () -> {
            long now = System.currentTimeMillis();
            Map<Long, Map<String, Long>> metrics = new HashMap<>();
            Stream.of(system.schoolMetrics(), academic.schoolMetrics(), assignment.schoolMetrics())
                    .flatMap(List::stream).forEach(row ->
                        metrics.computeIfAbsent(row.schoolId(), ignored -> new HashMap<>()).put(row.metric(), row.count()));
            var rows = system.schools().stream().map(s -> {
                var m = metrics.getOrDefault(s.id(), Map.of());
                return new SchoolStatisticsVO(s.id(), s.schoolName(), count(m,"userCount"),
                        count(m,"offeringCount"), count(m,"assignmentCount"), count(m,"submissionCount"));
            }).sorted(Comparator.<SchoolStatisticsVO>comparingLong(s -> switch (sortBy) {
                case "offeringCount" -> s.offeringCount();
                case "assignmentCount" -> s.assignmentCount();
                case "submissionCount" -> s.submissionCount();
                default -> s.userCount();
            }).reversed().thenComparingLong(SchoolStatisticsVO::schoolId)).toList();
            return new SchoolsVO(now, sortBy, new Page<>(rows, rows.size(), 1, rows.size()));
        });
        List<SchoolStatisticsVO> items = all.schools().items().stream().skip(offset).limit(size).toList();
        return new SchoolsVO(all.collectedAtMs(), sortBy, new Page<>(items, all.schools().total(), page, size));
    }

    public ResourcesVO resources(Long schoolId) {
        validateScope(schoolId);
        return cache.get("resources:" + schoolId, ResourcesVO.class, () -> {
            long now = System.currentTimeMillis();
            var f = values(files.summary(schoolId));
            var types = values(files.types(schoolId));
            var turns = values(ai.summary(schoolId));
            var statuses = buckets(turns, "PENDING","PENDING", "COMPLETED","COMPLETED", "FAILED","FAILED");
            return new ResourcesVO(now, schoolId, count(f,"uploadCount"), count(f,"assetCount"), count(f,"storageBytes"),
                    buckets(types, "IMAGE","IMAGE", "VIDEO","VIDEO", "AUDIO","AUDIO", "DOCUMENT","DOCUMENT", "OTHER","OTHER"),
                    statuses.stream().mapToLong(MetricCountVO::count).sum(), statuses);
        });
    }

    private void validateScope(Long schoolId) {
        StatisticsAccess.requireSuperAdmin();
        if (schoolId != null) {
            if (schoolId <= 0) throw new BizException(BizCode.INVALID_REQUEST);
            if (!system.schoolExists(schoolId)) throw new BizException(BizCode.RESOURCE_NOT_FOUND);
        }
    }
    private static Map<String, Long> values(List<MetricCount> rows) {
        Map<String, Long> result = new HashMap<>();
        rows.forEach(row -> result.put(row.metric(), row.count()));
        return result;
    }
    private static long count(Map<String, Long> values, String key) { return values.getOrDefault(key, 0L); }
    private static List<MetricCountVO> buckets(Map<String, Long> source, String... pairs) {
        List<MetricCountVO> result = new ArrayList<>();
        for (int i=0; i<pairs.length; i+=2) result.add(new MetricCountVO(pairs[i], count(source,pairs[i+1])));
        return List.copyOf(result);
    }
}
