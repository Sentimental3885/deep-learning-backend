package com.sentiexception.learning;

import com.sentiexception.assignment.StudentCoursework;
import com.sentiexception.common.auth.Role;
import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.common.result.Result;
import com.sentiexception.framework.auth.CurrentUser;
import com.sentiexception.framework.auth.RequireRole;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

@RestController
@RequestMapping("/api/learning")
class LearningHomeController {
    private static final ZoneId SCHOOL_ZONE = ZoneId.of("Asia/Shanghai");
    private final StudentCoursework coursework;

    LearningHomeController(StudentCoursework coursework) {
        this.coursework = coursework;
    }

    @RequireRole(Role.STUDENT)
    @GetMapping("/home")
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    Result<Home> home(@RequestParam(required = false) LocalDate weekStart) {
        LocalDate monday = weekStart == null
                ? LocalDate.now(SCHOOL_ZONE).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) : weekStart;
        if (monday.getDayOfWeek() != DayOfWeek.MONDAY) {
            throw new BizException(BizCode.INVALID_REQUEST, "weekStart 必须为周一");
        }
        var actor = CurrentUser.require();
        var now = Instant.now();
        var nearUntil = now.atZone(SCHOOL_ZONE).plusDays(7).toInstant();
        var counts = coursework.counts(actor, now, nearUntil);
        var byDate = coursework.deadlines(actor, monday.atStartOfDay(SCHOOL_ZONE).toInstant(),
                        monday.plusWeeks(1).atStartOfDay(SCHOOL_ZONE).toInstant(), false).stream()
                .collect(Collectors.groupingBy(item -> item.dueAt().atZone(SCHOOL_ZONE).toLocalDate(), Collectors.counting()));
        var days = IntStream.range(0, 7).mapToObj(monday::plusDays)
                .map(day -> new Day(day, byDate.getOrDefault(day, 0L))).toList();
        return Result.success(new Home(monday, days, new Counts(counts.pendingSubmission(), counts.nearDeadline(),
                counts.graded(), 0), coursework.deadlines(actor, now, nearUntil, true), List.of(),
                coursework.recentFeedback(actor)));
    }

    record Counts(long pendingSubmission, long nearDeadline, long graded, long incompleteTodo) {}
    record Day(LocalDate date, long deadlineCount) {}
    record Home(LocalDate weekStart, List<Day> days, Counts counts, List<StudentCoursework.AssignmentItem> upcomingAssignments,
                List<Object> todos, List<StudentCoursework.FeedbackItem> recentFeedback) {}
}
