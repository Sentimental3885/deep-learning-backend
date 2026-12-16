package com.sentiexception.learning.service;

import com.sentiexception.assignment.service.StudentCourseworkService;
import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.framework.context.CurrentUser;
import com.sentiexception.learning.domain.vo.HomeVO;
import com.sentiexception.learning.domain.vo.LearningCountsVO;
import com.sentiexception.learning.domain.vo.LearningDayVO;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class LearningHomeService {
    static final ZoneId SCHOOL_ZONE = ZoneId.of("Asia/Shanghai");
    private final StudentCourseworkService coursework;
    private final TodoService todos;

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public HomeVO home(LocalDate weekStart) {
        LocalDate monday = monday(weekStart);
        var actor = CurrentUser.require();
        var now = Instant.now();
        var nearUntil = now.atZone(SCHOOL_ZONE).plusDays(7).toInstant();
        var counts = coursework.counts(actor, now, nearUntil);
        var byDate = coursework.deadlines(actor, monday.atStartOfDay(SCHOOL_ZONE).toInstant(),
                        monday.plusWeeks(1).atStartOfDay(SCHOOL_ZONE).toInstant(), false).stream()
                .collect(Collectors.groupingBy(item -> item.dueAt().atZone(SCHOOL_ZONE).toLocalDate(), Collectors.counting()));
        var days = IntStream.range(0, 7).mapToObj(monday::plusDays)
                .map(day -> new LearningDayVO(day, byDate.getOrDefault(day, 0L))).toList();
        return new HomeVO(monday, days, new LearningCountsVO(counts.pendingSubmission(), counts.nearDeadline(),
                counts.graded(), todos.incomplete(actor.userId())), coursework.deadlines(actor, now, nearUntil, true),
                todos.items(actor.userId(), 0, 10),
                coursework.recentFeedback(actor));
    }

    static LocalDate monday(LocalDate date) {
        LocalDate start = date == null
                ? LocalDate.now(SCHOOL_ZONE).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) : date;
        if (start.getDayOfWeek() != DayOfWeek.MONDAY) {
            throw new BizException(BizCode.INVALID_REQUEST, "weekStart 必须为周一");
        }
        return start;
    }
}
