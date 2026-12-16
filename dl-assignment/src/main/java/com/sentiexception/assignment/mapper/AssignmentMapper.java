package com.sentiexception.assignment.mapper;

import com.sentiexception.assignment.domain.dto.AssignmentSaveDTO;
import com.sentiexception.assignment.domain.enums.AssignmentType;
import com.sentiexception.assignment.domain.po.AssignmentPO;
import com.sentiexception.assignment.domain.vo.AssignmentVO;
import com.sentiexception.assignment.domain.vo.GroupProgressVO;
import com.sentiexception.common.auth.Role;
import com.sentiexception.framework.auth.LoginPrincipal;
import com.sentiexception.framework.jdbc.GeneratedIds;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class AssignmentMapper {
    private static final String ASSIGNMENT_PROJECTION = """
            a.id, a.type, a.title, a.requirements, a.submission_instructions AS submissionInstructions,
            a.grading_instructions AS gradingInstructions, a.due_at_ms, a.max_score AS maxScore,
            a.published_at_ms, s.id AS submissionId, g.published_at_ms AS gradePublished, m.group_id AS groupId,
            (SELECT COUNT(*) FROM coursework_group_task t WHERE t.group_id = m.group_id) AS taskCount,
            (SELECT COUNT(*) FROM coursework_group_task t WHERE t.group_id = m.group_id AND t.status = 'COMPLETED') AS completedTasks
            """;
    private final JdbcClient db;

    public Long countAssignments(long offeringId, boolean student, String kind) {
        return db.sql("""
                SELECT COUNT(*) FROM coursework_assignment a WHERE a.offering_id = :offering
                AND (NOT :student OR a.published_at_ms IS NOT NULL) AND (:kind IS NULL OR a.type = :kind)
                """).param("offering", offeringId).param("student", student).param("kind", kind).query(Long.class).single();
    }

    public List<AssignmentVO> findAssignments(boolean student, LoginPrincipal actor, long offeringId, String kind,
                                              int size, long offset) {
        return viewQuery(student, actor.userId(), offeringId,
                " AND (:kind IS NULL OR a.type = :kind) ORDER BY a.due_at_ms, a.id LIMIT :size OFFSET :offset")
                .param("kind", kind)
                .param("size", size).param("offset", offset).query(AssignmentMapper::view).list();
    }

    public Optional<AssignmentVO> findAssignment(LoginPrincipal actor, long offeringId, long assignmentId) {
        return viewQuery(actor.role() == Role.STUDENT, actor.userId(), offeringId, " AND a.id = :id")
                .param("id", assignmentId).query(AssignmentMapper::view).optional();
    }

    public long insertAssignment(long offeringId, AssignmentSaveDTO input) {
        return GeneratedIds.insert(bind(db.sql("""
                INSERT INTO coursework_assignment (offering_id, type, title, requirements, submission_instructions,
                                                   grading_instructions, due_at_ms, max_score)
                VALUES (:offering, :kind, :title, :requirements, :submission, :grading, :due, :max)
                """).param("offering", offeringId), input));
    }

    public int updateAssignment(long assignmentId, AssignmentSaveDTO input) {
        return bind(db.sql("""
                UPDATE coursework_assignment SET title = :title, requirements = :requirements,
                       submission_instructions = :submission, grading_instructions = :grading,
                       due_at_ms = :due, max_score = :max WHERE id = :id
                """).param("id", assignmentId), input).update();
    }

    public int publish(long assignmentId, long now) {
        return db.sql("UPDATE coursework_assignment SET published_at_ms = :now WHERE id = :id")
                    .param("id", assignmentId).param("now", now).update();
    }

    public Optional<AssignmentPO> findById(boolean lock, long id, long offeringId, boolean published) {
        return db.sql("""
                SELECT id, type, title, due_at_ms AS dueAtMs, max_score AS maxScore, published_at_ms AS publishedAtMs
                FROM coursework_assignment WHERE id = :id AND offering_id = :offering
                AND (NOT :published OR published_at_ms IS NOT NULL)
                """ + (lock ? " FOR UPDATE" : "")).param("id", id).param("offering", offeringId)
                .param("published", published).query(AssignmentPO.class).optional();
    }

    private JdbcClient.StatementSpec viewQuery(boolean student, long userId, long offeringId, String suffix) {
        return db.sql("SELECT " + ASSIGNMENT_PROJECTION + """
                FROM coursework_assignment a
                LEFT JOIN coursework_group_member m ON m.assignment_id = a.id AND m.user_id = :user AND :student
                LEFT JOIN coursework_submission s ON s.assignment_id = a.id AND :student
                    AND ((a.type = 'INDIVIDUAL' AND s.user_id = :user) OR s.group_id = m.group_id)
                LEFT JOIN coursework_grade g ON g.submission_id = s.id
                WHERE a.offering_id = :offering AND (NOT :student OR a.published_at_ms IS NOT NULL)
                """ + suffix).param("user", userId).param("student", student).param("offering", offeringId);
    }

    private static AssignmentVO view(java.sql.ResultSet row, int index) throws java.sql.SQLException {
        Long published = row.getObject("published_at_ms", Long.class);
        boolean feedback = row.getObject("gradePublished", Long.class) != null;
        String state = feedback ? "GRADED" : row.getObject("submissionId", Long.class) != null
                ? "SUBMITTED" : "NOT_SUBMITTED";
        Long groupId = row.getObject("groupId", Long.class);
        var group = groupId == null ? null : new GroupProgressVO(groupId, row.getLong("completedTasks"), row.getLong("taskCount"));
        return new AssignmentVO(row.getLong("id"), AssignmentType.valueOf(row.getString("type")), row.getString("title"), row.getString("requirements"),
                row.getString("submissionInstructions"), row.getString("gradingInstructions"),
                Instant.ofEpochMilli(row.getLong("due_at_ms")), row.getBigDecimal("maxScore"),
                published == null ? null : Instant.ofEpochMilli(published), state, feedback, group);
    }

    private static JdbcClient.StatementSpec bind(JdbcClient.StatementSpec query, AssignmentSaveDTO input) {
        return query.param("kind", input.type().name()).param("title", input.title().strip()).param("requirements", input.requirements())
                .param("submission", input.submissionInstructions()).param("grading", input.gradingInstructions())
                .param("due", input.dueAt().toEpochMilli()).param("max", input.maxScore());
    }
}
