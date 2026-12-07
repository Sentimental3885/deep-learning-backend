package com.sentiexception.assignment;

import com.sentiexception.academic.OfferingAccess;
import com.sentiexception.common.auth.Role;
import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.common.result.Page;
import com.sentiexception.common.result.Result;
import com.sentiexception.framework.auth.CurrentUser;
import com.sentiexception.framework.auth.RequireRole;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

@RestController
@RequestMapping("/api/academic/offerings/{offeringId}/assignments")
class AssignmentController {
    private static final String ASSIGNMENT_PROJECTION = """
            a.id, a.type, a.title, a.requirements, a.submission_instructions AS submissionInstructions,
            a.grading_instructions AS gradingInstructions, a.due_at_ms, a.max_score AS maxScore,
            a.published_at_ms, s.id AS submissionId, g.published_at_ms AS gradePublished, m.group_id AS groupId,
            (SELECT COUNT(*) FROM coursework_group_task t WHERE t.group_id = m.group_id) AS taskCount,
            (SELECT COUNT(*) FROM coursework_group_task t WHERE t.group_id = m.group_id AND t.status = 'COMPLETED') AS completedTasks
            """;
    private final JdbcClient db;
    private final OfferingAccess access;

    AssignmentController(JdbcClient db, OfferingAccess access) {
        this.db = db;
        this.access = access;
    }

    @GetMapping
    Result<Page<View>> list(@PathVariable long offeringId, @RequestParam(required = false) Kind type,
                            @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "20") int size) {
        long offset = Page.offset(page, size);
        var actor = CurrentUser.require();
        access.requireMember(actor, offeringId);
        String kind = type == null ? null : type.name();
        boolean student = actor.role() == Role.STUDENT;
        long total = db.sql("""
                SELECT COUNT(*) FROM coursework_assignment a WHERE a.offering_id = :offering
                AND (NOT :student OR a.published_at_ms IS NOT NULL) AND (:kind IS NULL OR a.type = :kind)
                """).param("offering", offeringId).param("student", student).param("kind", kind).query(Long.class).single();
        var items = viewQuery(student, actor.userId(), offeringId,
                " AND (:kind IS NULL OR a.type = :kind) ORDER BY a.due_at_ms, a.id LIMIT :size OFFSET :offset")
                .param("kind", kind)
                .param("size", size).param("offset", offset).query(AssignmentController::view).list();
        return Result.success(new Page<>(items, total, page, size));
    }

    @GetMapping("/{assignmentId}")
    Result<View> get(@PathVariable long offeringId, @PathVariable long assignmentId) {
        var actor = CurrentUser.require();
        access.requireMember(actor, offeringId);
        return Result.success(viewQuery(actor.role() == Role.STUDENT, actor.userId(), offeringId, " AND a.id = :id")
                .param("id", assignmentId).query(AssignmentController::view).optional()
                .orElseThrow(() -> new BizException(BizCode.RESOURCE_NOT_FOUND)));
    }

    @RequireRole(Role.TEACHER)
    @PostMapping
    @Transactional
    Result<View> create(@PathVariable long offeringId, @RequestBody Input input) {
        access.requireManager(CurrentUser.require(), offeringId, true);
        validate(input);
        var key = new GeneratedKeyHolder();
        bind(db.sql("""
                INSERT INTO coursework_assignment (offering_id, type, title, requirements, submission_instructions,
                                                   grading_instructions, due_at_ms, max_score)
                VALUES (:offering, :kind, :title, :requirements, :submission, :grading, :due, :max)
                """).param("offering", offeringId), input).update(key, "id");
        return get(offeringId, Objects.requireNonNull(key.getKey()).longValue());
    }

    @RequireRole(Role.TEACHER)
    @PutMapping("/{assignmentId}")
    @Transactional
    Result<View> update(@PathVariable long offeringId, @PathVariable long assignmentId, @RequestBody Input input) {
        access.requireManager(CurrentUser.require(), offeringId, true);
        validate(input);
        var assignment = require(db, offeringId, assignmentId, false, true);
        if (assignment.publishedAtMs() != null) {
            throw new BizException(BizCode.BUSINESS_CONFLICT, "已发布的作业不可编辑");
        }
        if (assignment.type() != input.type()) {
            throw new BizException(BizCode.BUSINESS_CONFLICT, "创建后不可更改作业类型");
        }
        bind(db.sql("""
                UPDATE coursework_assignment SET title = :title, requirements = :requirements,
                       submission_instructions = :submission, grading_instructions = :grading,
                       due_at_ms = :due, max_score = :max WHERE id = :id
                """).param("id", assignmentId), input).update();
        return get(offeringId, assignmentId);
    }

    @RequireRole(Role.TEACHER)
    @PostMapping("/{assignmentId}/publish")
    @Transactional
    Result<View> publish(@PathVariable long offeringId, @PathVariable long assignmentId) {
        access.requireManager(CurrentUser.require(), offeringId, true);
        var assignment = require(db, offeringId, assignmentId, false, true);
        if (assignment.publishedAtMs() == null) {
            long now = System.currentTimeMillis();
            if (assignment.dueAtMs() <= now) {
                throw new BizException(BizCode.SUBMISSION_CLOSED);
            }
            db.sql("UPDATE coursework_assignment SET published_at_ms = :now WHERE id = :id")
                    .param("id", assignmentId).param("now", now).update();
        }
        return get(offeringId, assignmentId);
    }

    static Assignment require(JdbcClient db, long offeringId, long id, boolean published, boolean lock) {
        return db.sql("""
                SELECT id, type, title, due_at_ms AS dueAtMs, max_score AS maxScore, published_at_ms AS publishedAtMs
                FROM coursework_assignment WHERE id = :id AND offering_id = :offering
                AND (NOT :published OR published_at_ms IS NOT NULL)
                """ + (lock ? " FOR UPDATE" : "")).param("id", id).param("offering", offeringId)
                .param("published", published).query(Assignment.class).optional()
                .orElseThrow(() -> new BizException(BizCode.RESOURCE_NOT_FOUND));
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

    private static View view(java.sql.ResultSet row, int index) throws java.sql.SQLException {
        Long published = row.getObject("published_at_ms", Long.class);
        boolean feedback = row.getObject("gradePublished", Long.class) != null;
        String state = feedback ? "GRADED" : row.getObject("submissionId", Long.class) != null
                ? "SUBMITTED" : "NOT_SUBMITTED";
        Long groupId = row.getObject("groupId", Long.class);
        var group = groupId == null ? null : new GroupProgress(groupId, row.getLong("completedTasks"), row.getLong("taskCount"));
        return new View(row.getLong("id"), Kind.valueOf(row.getString("type")), row.getString("title"), row.getString("requirements"),
                row.getString("submissionInstructions"), row.getString("gradingInstructions"),
                Instant.ofEpochMilli(row.getLong("due_at_ms")), row.getBigDecimal("maxScore"),
                published == null ? null : Instant.ofEpochMilli(published), state, feedback, group);
    }

    private static JdbcClient.StatementSpec bind(JdbcClient.StatementSpec query, Input input) {
        return query.param("kind", input.type().name()).param("title", input.title().strip()).param("requirements", input.requirements())
                .param("submission", input.submissionInstructions()).param("grading", input.gradingInstructions())
                .param("due", input.dueAt().toEpochMilli()).param("max", input.maxScore());
    }

    private static void validate(Input input) {
        if (input.type() == null || input.title() == null || input.title().isBlank()
                || input.title().length() > 128 || input.dueAt() == null || input.maxScore() == null
                || input.maxScore().signum() <= 0 || !scoreFits(input.maxScore())
                || tooLong(input.requirements()) || tooLong(input.submissionInstructions())
                || tooLong(input.gradingInstructions())) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
    }

    static boolean tooLong(String text) {
        return text != null && text.length() > 8000;
    }

    static boolean scoreFits(BigDecimal score) {
        return score.compareTo(new BigDecimal("9999999.99")) <= 0 && score.stripTrailingZeros().scale() <= 2;
    }

    enum Kind { INDIVIDUAL, GROUP }
    record Input(Kind type, String title, String requirements, String submissionInstructions,
                 String gradingInstructions, Instant dueAt, BigDecimal maxScore) {}
    record Assignment(long id, Kind type, String title, long dueAtMs, BigDecimal maxScore, Long publishedAtMs) {}
    record GroupProgress(long id, long completedTasks, long totalTasks) {}
    record View(long id, Kind type, String title, String requirements, String submissionInstructions,
                String gradingInstructions, Instant dueAt, BigDecimal maxScore, Instant publishedAt,
                String submissionStatus, boolean feedbackAvailable, GroupProgress groupSummary) {}
}
