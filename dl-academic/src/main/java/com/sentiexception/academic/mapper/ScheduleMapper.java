package com.sentiexception.academic.mapper;

import com.sentiexception.academic.domain.query.TermDates;
import com.sentiexception.academic.domain.query.TimetableRow;
import com.sentiexception.academic.domain.vo.ScheduleSlotVO;
import com.sentiexception.framework.auth.LoginPrincipal;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class ScheduleMapper {
    private static final String SLOT_COLUMNS = """
            s.day_of_week AS dayOfWeek, s.start_section AS startSection, s.end_section AS endSection,
            s.start_week AS startWeek, s.end_week AS endWeek, s.week_pattern AS weekPattern, s.classroom
            """;
    private final JdbcClient db;

    public List<ScheduleSlotVO> findSlots(long offeringId) {
        return db.sql("SELECT " + SLOT_COLUMNS + """
                FROM academic_schedule_slot s WHERE s.offering_id = :id
                ORDER BY s.day_of_week, s.start_section, s.start_week, s.id
                """).param("id", offeringId).query(ScheduleSlotVO.class).list();
    }

    public int deleteSlots(long offeringId) {
        return db.sql("DELETE FROM academic_schedule_slot WHERE offering_id = :id").param("id", offeringId).update();
    }

    public int insertSlot(long offeringId, ScheduleSlotVO slot) {
        return db.sql("""
                    INSERT INTO academic_schedule_slot (offering_id, day_of_week, start_section, end_section,
                                                        start_week, end_week, week_pattern, classroom)
                    VALUES (:id, :day, :startSection, :endSection, :startWeek, :endWeek, :pattern, :classroom)
                    """).param("id", offeringId).param("day", slot.dayOfWeek())
                    .param("startSection", slot.startSection()).param("endSection", slot.endSection())
                    .param("startWeek", slot.startWeek()).param("endWeek", slot.endWeek())
                    .param("pattern", slot.weekPattern().name()).param("classroom", slot.classroom()).update();
    }

    public List<TimetableRow> findTimetable(LoginPrincipal actor, long termId, long week) {
        return db.sql("SELECT o.id AS offeringId, c.name AS courseName, " + SLOT_COLUMNS + """
                FROM academic_enrollment e JOIN academic_offering o ON o.id = e.offering_id
                JOIN academic_course c ON c.id = o.course_id JOIN academic_schedule_slot s ON s.offering_id = o.id
                WHERE e.user_id = :user AND o.term_id = :term AND :week BETWEEN s.start_week AND s.end_week
                AND (s.week_pattern = 'ALL' OR s.week_pattern = :parity)
                ORDER BY s.day_of_week, s.start_section, o.id
                """).param("user", actor.userId()).param("term", termId).param("week", week)
                .param("parity", week % 2 == 0 ? "EVEN" : "ODD").query(TimetableRow.class).list();
    }

    public Optional<TermDates> findTerm(long termId, long schoolId) {
        return db.sql("""
                SELECT start_date AS startDate, end_date AS endDate FROM academic_term WHERE id = :id AND school_id = :school
                """).param("id", termId).param("school", schoolId).query(TermDates.class).optional();
    }
}
