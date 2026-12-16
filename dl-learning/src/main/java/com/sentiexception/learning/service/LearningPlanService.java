package com.sentiexception.learning.service;

import com.sentiexception.assignment.service.StudentCourseworkService;
import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.framework.context.CurrentUser;
import com.sentiexception.learning.domain.dto.CapacityDTO;
import com.sentiexception.learning.domain.dto.PlanDTO;
import com.sentiexception.learning.domain.po.LearningPlanPO;
import com.sentiexception.learning.domain.vo.CalendarDayVO;
import com.sentiexception.learning.domain.vo.CapacityVO;
import com.sentiexception.learning.domain.vo.PlanVO;
import com.sentiexception.learning.mapper.LearningPlanMapper;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class LearningPlanService {
    private final LearningPlanMapper mapper;
    private final StudentCourseworkService coursework;

    public List<CalendarDayVO> calendar(LocalDate weekStart) {
        LocalDate monday = LearningHomeService.monday(weekStart);
        var actor = CurrentUser.require();
        var plans = mapper.findPlans(actor, monday).stream().collect(Collectors.groupingBy(PlanVO::date));
        var deadlines = coursework.deadlines(actor, monday.atStartOfDay(LearningHomeService.SCHOOL_ZONE).toInstant(),
                        monday.plusWeeks(1).atStartOfDay(LearningHomeService.SCHOOL_ZONE).toInstant(), false)
                .stream().collect(Collectors.groupingBy(item -> item.dueAt()
                        .atZone(LearningHomeService.SCHOOL_ZONE).toLocalDate()));
        CapacityVO capacity = capacityFor(actor.userId());
        return IntStream.range(0, 7).mapToObj(monday::plusDays).map(date -> {
            var entries = plans.getOrDefault(date, List.of());
            long planned = entries.stream().mapToLong(PlanVO::estimatedMinutes).sum();
            int available = date.getDayOfWeek().getValue() >= DayOfWeek.SATURDAY.getValue()
                    ? capacity.weekendMinutes() : capacity.weekdayMinutes();
            return new CalendarDayVO(date, available, planned, planned > available, entries,
                    deadlines.getOrDefault(date, List.of()));
        }).toList();
    }

    public PlanVO createPlan(PlanDTO input) {
        String title = checkedText(input.title(), 128);
        if (input.date() == null || input.estimatedMinutes() == null || input.estimatedMinutes() < 1
                || input.estimatedMinutes() > 1440) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        var entity = LearningPlanPO.builder()
                .userId(user())
                .title(title)
                .planDate(input.date())
                .estimatedMinutes(input.estimatedMinutes())
                .build();
        mapper.insert(entity);
        long id = entity.getId();
        return new PlanVO(id, title, input.date(), input.estimatedMinutes());
    }

    public CapacityVO capacity() {
        return capacityFor(user());
    }

    public CapacityVO saveCapacity(CapacityDTO request) {
        if (!validCapacity(request.weekdayMinutes()) || !validCapacity(request.weekendMinutes())) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        mapper.saveCapacity(request, user());
        return new CapacityVO(request.weekdayMinutes(), request.weekendMinutes());
    }

    private CapacityVO capacityFor(long user) {
        return mapper.findCapacity(user).orElse(new CapacityVO(120, 180));
    }

    static String checkedText(String text, int max) {
        if (text == null || text.isBlank() || text.length() > max) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        return text.strip();
    }

    private static boolean validCapacity(Integer minutes) {
        return minutes != null && minutes >= 0 && minutes <= 1440;
    }

    private static long user() {
        return CurrentUser.require().userId();
    }
}
