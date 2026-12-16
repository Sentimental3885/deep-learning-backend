package com.sentiexception.academic.service;

import com.sentiexception.academic.domain.dto.ScheduleDTO;
import com.sentiexception.academic.domain.dto.ScheduleSlotDTO;
import com.sentiexception.academic.domain.query.TermDates;
import com.sentiexception.academic.domain.vo.ClassEntryVO;
import com.sentiexception.academic.domain.vo.ScheduleSlotVO;
import com.sentiexception.academic.domain.vo.ScheduleVO;
import com.sentiexception.academic.domain.vo.TimetableDayVO;
import com.sentiexception.academic.domain.vo.TimetableVO;
import com.sentiexception.academic.mapper.ScheduleMapper;
import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.framework.context.CurrentUser;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ScheduleService {
    private final ScheduleMapper mapper;
    private final OfferingAccessService access;
    private final List<LocalTime> sectionStarts;
    private final int sectionMinutes;

    ScheduleService(ScheduleMapper mapper, OfferingAccessService access,
                       @Value("${dl.academic.section-starts:08:00,08:55,10:10,11:05,13:30,14:25,15:30,16:25,18:30,19:25,20:20,21:15}")
                       String sectionStarts, @Value("${dl.academic.section-minutes:45}") int sectionMinutes) {
        this.mapper = mapper;
        this.access = access;
        this.sectionStarts = java.util.Arrays.stream(sectionStarts.split(",")).map(String::strip)
                .map(LocalTime::parse).toList();
        if (sectionMinutes < 1 || sectionMinutes > 120 || this.sectionStarts.size() != 12
                || !this.sectionStarts.stream().distinct().sorted().toList().equals(this.sectionStarts)
                || this.sectionStarts.getLast().toSecondOfDay() + sectionMinutes * 60 >= 86400) {
            throw new IllegalArgumentException("课表须配置 12 个依次递增的节次开始时间和有效的单节时长");
        }
        this.sectionMinutes = sectionMinutes;
    }

    public ScheduleVO schedule(long offeringId) {
        access.requireManager(CurrentUser.require(), offeringId, false);
        var slots = mapper.findSlots(offeringId);
        return new ScheduleVO(slots);
    }

    @Transactional
    public ScheduleVO save(long offeringId, ScheduleDTO input) {
        var offering = access.requireManager(CurrentUser.require(), offeringId, true);
        var term = term(offering.termId(), offering.schoolId());
        if (input.slots() == null || input.slots().size() > 100) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        long weeks = 1 + ChronoUnit.WEEKS.between(monday(term.startDate()), monday(term.endDate()));
        var slots = input.slots().stream().map(slot -> validate(slot, weeks)).toList();
        mapper.deleteSlots(offeringId);
        for (ScheduleSlotVO slot : slots) {
            mapper.insertSlot(offeringId, slot);
        }
        return schedule(offeringId);
    }

    public TimetableVO timetable(long termId, LocalDate weekStart) {
        if (weekStart.getDayOfWeek() != DayOfWeek.MONDAY) {
            throw new BizException(BizCode.INVALID_REQUEST, "weekStart 必须为周一");
        }
        var actor = CurrentUser.require();
        var term = term(termId, actor.schoolId());
        long week = 1 + ChronoUnit.WEEKS.between(monday(term.startDate()), weekStart);
        var rows = mapper.findTimetable(actor, termId, week);
        var days = java.util.stream.IntStream.rangeClosed(1, 7).mapToObj(day -> {
            var date = weekStart.plusDays(day - 1);
            List<ClassEntryVO> classes = date.isBefore(term.startDate()) || date.isAfter(term.endDate()) ? List.of()
                    : rows.stream().filter(row -> row.dayOfWeek() == day).map(row -> new ClassEntryVO(row.offeringId(),
                    row.courseName(), row.classroom(), row.startSection(), row.endSection(),
                    sectionStarts.get(row.startSection() - 1), sectionStarts.get(row.endSection() - 1).plusMinutes(sectionMinutes)))
                    .toList();
            return new TimetableDayVO(date, classes);
        }).toList();
        return new TimetableVO(termId, weekStart, days);
    }

    private TermDates term(long termId, long schoolId) {
        return mapper.findTerm(termId, schoolId)
                .orElseThrow(() -> new BizException(BizCode.RESOURCE_NOT_FOUND));
    }

    private ScheduleSlotVO validate(ScheduleSlotDTO slot, long maxWeek) {
        if (slot == null || slot.dayOfWeek() < 1 || slot.dayOfWeek() > 7 || slot.startSection() < 1
                || slot.startSection() > slot.endSection() || slot.endSection() > sectionStarts.size()
                || slot.startWeek() < 1 || slot.startWeek() > slot.endWeek()
                || slot.endWeek() > Math.min(maxWeek, 53) || slot.weekPattern() == null) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        return new ScheduleSlotVO(slot.dayOfWeek(), slot.startSection(), slot.endSection(), slot.startWeek(), slot.endWeek(),
                slot.weekPattern(), OfferingService.required(slot.classroom(), 128));
    }

    private static LocalDate monday(LocalDate date) {
        return date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }
}
