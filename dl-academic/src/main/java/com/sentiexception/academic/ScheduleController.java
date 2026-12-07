package com.sentiexception.academic;

import com.sentiexception.common.auth.Role;
import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.common.result.Result;
import com.sentiexception.framework.auth.CurrentUser;
import com.sentiexception.framework.auth.RequireRole;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.List;

@RestController
@RequestMapping("/api/academic")
class ScheduleController {
    private static final String SLOT_COLUMNS = """
            s.day_of_week AS dayOfWeek, s.start_section AS startSection, s.end_section AS endSection,
            s.start_week AS startWeek, s.end_week AS endWeek, s.week_pattern AS weekPattern, s.classroom
            """;
    private final JdbcClient db;
    private final OfferingAccess access;
    private final List<LocalTime> sectionStarts;
    private final int sectionMinutes;

    ScheduleController(JdbcClient db, OfferingAccess access,
                       @Value("${dl.academic.section-starts:08:00,08:55,10:10,11:05,13:30,14:25,15:30,16:25,18:30,19:25,20:20,21:15}")
                       String sectionStarts, @Value("${dl.academic.section-minutes:45}") int sectionMinutes) {
        this.db = db;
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

    @RequireRole({Role.TEACHER, Role.SCHOOL_ADMIN, Role.SUPER_ADMIN})
    @GetMapping("/offerings/{offeringId}/schedule")
    Result<Schedule> schedule(@PathVariable long offeringId) {
        access.requireManager(CurrentUser.require(), offeringId, false);
        var slots = db.sql("SELECT " + SLOT_COLUMNS + """
                FROM academic_schedule_slot s WHERE s.offering_id = :id
                ORDER BY s.day_of_week, s.start_section, s.start_week, s.id
                """).param("id", offeringId).query(Slot.class).list();
        return Result.success(new Schedule(slots));
    }

    @RequireRole({Role.TEACHER, Role.SCHOOL_ADMIN, Role.SUPER_ADMIN})
    @PutMapping("/offerings/{offeringId}/schedule")
    @Transactional
    Result<Schedule> save(@PathVariable long offeringId, @RequestBody Schedule input) {
        var offering = access.requireManager(CurrentUser.require(), offeringId, true);
        var term = term(offering.termId(), offering.schoolId());
        if (input.slots() == null || input.slots().size() > 100) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        long weeks = 1 + ChronoUnit.WEEKS.between(monday(term.startDate()), monday(term.endDate()));
        var slots = input.slots().stream().map(slot -> validate(slot, weeks)).toList();
        db.sql("DELETE FROM academic_schedule_slot WHERE offering_id = :id").param("id", offeringId).update();
        for (Slot slot : slots) {
            db.sql("""
                    INSERT INTO academic_schedule_slot (offering_id, day_of_week, start_section, end_section,
                                                        start_week, end_week, week_pattern, classroom)
                    VALUES (:id, :day, :startSection, :endSection, :startWeek, :endWeek, :pattern, :classroom)
                    """).param("id", offeringId).param("day", slot.dayOfWeek())
                    .param("startSection", slot.startSection()).param("endSection", slot.endSection())
                    .param("startWeek", slot.startWeek()).param("endWeek", slot.endWeek())
                    .param("pattern", slot.weekPattern().name()).param("classroom", slot.classroom()).update();
        }
        return schedule(offeringId);
    }

    @RequireRole(Role.STUDENT)
    @GetMapping("/my-timetable")
    Result<Timetable> timetable(@RequestParam long termId, @RequestParam LocalDate weekStart) {
        if (weekStart.getDayOfWeek() != DayOfWeek.MONDAY) {
            throw new BizException(BizCode.INVALID_REQUEST, "weekStart 必须为周一");
        }
        var actor = CurrentUser.require();
        var term = term(termId, actor.schoolId());
        long week = 1 + ChronoUnit.WEEKS.between(monday(term.startDate()), weekStart);
        var rows = db.sql("SELECT o.id AS offeringId, c.name AS courseName, " + SLOT_COLUMNS + """
                FROM academic_enrollment e JOIN academic_offering o ON o.id = e.offering_id
                JOIN academic_course c ON c.id = o.course_id JOIN academic_schedule_slot s ON s.offering_id = o.id
                WHERE e.user_id = :user AND o.term_id = :term AND :week BETWEEN s.start_week AND s.end_week
                AND (s.week_pattern = 'ALL' OR s.week_pattern = :parity)
                ORDER BY s.day_of_week, s.start_section, o.id
                """).param("user", actor.userId()).param("term", termId).param("week", week)
                .param("parity", week % 2 == 0 ? "EVEN" : "ODD").query(TimetableRow.class).list();
        var days = java.util.stream.IntStream.rangeClosed(1, 7).mapToObj(day -> {
            var date = weekStart.plusDays(day - 1);
            List<ClassEntry> classes = date.isBefore(term.startDate()) || date.isAfter(term.endDate()) ? List.of()
                    : rows.stream().filter(row -> row.dayOfWeek() == day).map(row -> new ClassEntry(row.offeringId(),
                    row.courseName(), row.classroom(), row.startSection(), row.endSection(),
                    sectionStarts.get(row.startSection() - 1), sectionStarts.get(row.endSection() - 1).plusMinutes(sectionMinutes)))
                    .toList();
            return new TimetableDay(date, classes);
        }).toList();
        return Result.success(new Timetable(termId, weekStart, days));
    }

    private TermDates term(long termId, long schoolId) {
        return db.sql("""
                SELECT start_date AS startDate, end_date AS endDate FROM academic_term WHERE id = :id AND school_id = :school
                """).param("id", termId).param("school", schoolId).query(TermDates.class).optional()
                .orElseThrow(() -> new BizException(BizCode.RESOURCE_NOT_FOUND));
    }

    private Slot validate(Slot slot, long maxWeek) {
        if (slot == null || slot.dayOfWeek() < 1 || slot.dayOfWeek() > 7 || slot.startSection() < 1
                || slot.startSection() > slot.endSection() || slot.endSection() > sectionStarts.size()
                || slot.startWeek() < 1 || slot.startWeek() > slot.endWeek()
                || slot.endWeek() > Math.min(maxWeek, 53) || slot.weekPattern() == null) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        return new Slot(slot.dayOfWeek(), slot.startSection(), slot.endSection(), slot.startWeek(), slot.endWeek(),
                slot.weekPattern(), AcademicAdministrationController.required(slot.classroom(), 128));
    }

    private static LocalDate monday(LocalDate date) {
        return date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    enum WeekPattern { ALL, ODD, EVEN }
    record Slot(int dayOfWeek, int startSection, int endSection, int startWeek, int endWeek,
                WeekPattern weekPattern, String classroom) {}
    record Schedule(List<Slot> slots) {}
    record TermDates(LocalDate startDate, LocalDate endDate) {}
    record TimetableRow(long offeringId, String courseName, int dayOfWeek, int startSection, int endSection,
                        int startWeek, int endWeek, WeekPattern weekPattern, String classroom) {}
    record ClassEntry(long offeringId, String courseName, String classroom, int startSection, int endSection,
                      LocalTime startTime, LocalTime endTime) {}
    record TimetableDay(LocalDate date, List<ClassEntry> classes) {}
    record Timetable(long termId, LocalDate weekStart, List<TimetableDay> days) {}
}
