package com.sentiexception.assignment;

import com.sentiexception.academic.OfferingAssignmentCounts;
import com.sentiexception.framework.auth.LoginPrincipal;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

@Service
public class StudentCoursework implements OfferingAssignmentCounts {
    private static final String AVAILABLE = """
             FROM coursework_assignment a
             JOIN academic_enrollment e ON e.offering_id = a.offering_id AND e.user_id = :user
             JOIN academic_offering o ON o.id = a.offering_id
             JOIN academic_term t ON t.id = o.term_id AND t.school_id = :school
             JOIN academic_course c ON c.id = o.course_id
             LEFT JOIN coursework_group_member m ON m.assignment_id = a.id AND m.user_id = e.user_id
             LEFT JOIN coursework_submission s ON s.assignment_id = a.id
                 AND ((a.type = 'INDIVIDUAL' AND s.user_id = e.user_id) OR s.group_id = m.group_id)
             LEFT JOIN coursework_grade g ON g.submission_id = s.id AND g.published_at_ms IS NOT NULL
             WHERE a.published_at_ms IS NOT NULL
            """;
    private final JdbcClient db;

    StudentCoursework(JdbcClient db) {
        this.db = db;
    }

    @Override
    public long pending(LoginPrincipal actor, long offeringId) {
        return actorQuery("SELECT COUNT(*)" + AVAILABLE + " AND a.offering_id = :offering AND s.id IS NULL", actor)
                .param("offering", offeringId).query(Long.class).single();
    }

    public Counts counts(LoginPrincipal actor, Instant now, Instant nearUntil) {
        return actorQuery("""
                SELECT COUNT(CASE WHEN s.id IS NULL THEN 1 END) AS pendingSubmission,
                       COUNT(CASE WHEN s.id IS NULL AND a.due_at_ms >= :now AND a.due_at_ms < :end THEN 1 END) AS nearDeadline,
                       COUNT(g.submission_id) AS graded
                """ + AVAILABLE, actor).param("now", now.toEpochMilli()).param("end", nearUntil.toEpochMilli())
                .query(Counts.class).single();
    }

    public List<AssignmentItem> deadlines(LoginPrincipal actor, Instant start, Instant end, boolean unsubmittedOnly) {
        return actorQuery("""
                SELECT a.offering_id, a.id AS assignment_id, a.title, c.name AS course_name, a.due_at_ms, a.type, m.group_id,
                       s.id AS submission_id, g.submission_id AS graded_submission_id
                """ + AVAILABLE + """
                 AND a.due_at_ms >= :start AND a.due_at_ms < :end AND (NOT :pending OR s.id IS NULL)
                 ORDER BY a.due_at_ms, a.id
                """, actor).param("start", start.toEpochMilli()).param("end", end.toEpochMilli())
                .param("pending", unsubmittedOnly).query((row, index) -> new AssignmentItem(
                        row.getLong("offering_id"), row.getLong("assignment_id"), row.getString("title"),
                        row.getString("course_name"), Instant.ofEpochMilli(row.getLong("due_at_ms")), row.getString("type"),
                        row.getObject("group_id", Long.class),
                        row.getObject("graded_submission_id") != null ? "GRADED"
                                : row.getObject("submission_id") != null ? "SUBMITTED" : "NOT_SUBMITTED")).list();
    }

    public List<FeedbackItem> recentFeedback(LoginPrincipal actor) {
        return actorQuery("""
                SELECT a.offering_id, a.id AS assignment_id, a.title, c.name AS course_name, s.id AS submission_id,
                       g.score, a.max_score, g.comment, g.published_at_ms
                """ + AVAILABLE + """
                 AND g.submission_id IS NOT NULL ORDER BY g.published_at_ms DESC, s.id DESC LIMIT 10
                """, actor).query((row, index) -> new FeedbackItem(row.getLong("offering_id"),
                row.getLong("assignment_id"), row.getLong("submission_id"), row.getString("title"),
                row.getString("course_name"), row.getBigDecimal("score"), row.getBigDecimal("max_score"),
                row.getString("comment"), Instant.ofEpochMilli(row.getLong("published_at_ms")))).list();
    }

    private JdbcClient.StatementSpec actorQuery(String sql, LoginPrincipal actor) {
        return db.sql(sql).param("user", actor.userId()).param("school", actor.schoolId());
    }

    public record Counts(long pendingSubmission, long nearDeadline, long graded) {}
    public record AssignmentItem(long offeringId, long assignmentId, String title, String courseName,
                                 Instant dueAt, String type, Long groupId, String submissionStatus) {}
    public record FeedbackItem(long offeringId, long assignmentId, long submissionId, String title, String courseName,
                               java.math.BigDecimal score, java.math.BigDecimal maxScore, String comment, Instant publishedAt) {}
}
