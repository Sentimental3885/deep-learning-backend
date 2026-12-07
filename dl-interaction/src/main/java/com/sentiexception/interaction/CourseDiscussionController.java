package com.sentiexception.interaction;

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

import java.time.Instant;
import java.util.List;
import java.util.Objects;

@RestController
@RequestMapping("/api/academic/offerings/{offeringId}")
class CourseDiscussionController {
    private static final String QUESTION_COLUMNS = """
            q.id, q.title, q.description, q.reply, q.replied_by AS repliedBy, q.user_id AS userId,
            COALESCE(s.name, u.stid) AS authorName, q.created_at_ms AS createdAtMs, q.replied_at_ms AS repliedAtMs
            """;
    private static final String QUESTION_SCOPE = """
             FROM interaction_question q JOIN `user` u ON u.id = q.user_id LEFT JOIN student s ON s.user_id = q.user_id
             WHERE q.offering_id = :offering
            """;
    private final JdbcClient db;
    private final OfferingAccess access;
    private final Notifications notifications;

    CourseDiscussionController(JdbcClient db, OfferingAccess access, Notifications notifications) {
        this.db = db;
        this.access = access;
        this.notifications = notifications;
    }

    @GetMapping("/questions")
    Result<Page<Question>> questions(@PathVariable long offeringId, @RequestParam(required = false) Status status,
                                     @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "20") int size) {
        access.requireMember(CurrentUser.require(), offeringId);
        long offset = Page.offset(page, size);
        String filter = QUESTION_SCOPE + switch (status == null ? Status.ALL : status) {
            case PENDING -> " AND q.replied_at_ms IS NULL";
            case ANSWERED -> " AND q.replied_at_ms IS NOT NULL";
            case ALL -> "";
        };
        long count = db.sql("SELECT COUNT(*)" + filter).param("offering", offeringId).query(Long.class).single();
        var items = db.sql("SELECT " + QUESTION_COLUMNS + filter + " ORDER BY q.id DESC LIMIT :size OFFSET :offset")
                .param("offering", offeringId).param("size", size).param("offset", offset).query(QuestionRow.class)
                .list().stream().map(QuestionRow::view).toList();
        return Result.success(new Page<>(items, count, page, size));
    }

    @RequireRole(Role.STUDENT)
    @PostMapping("/questions")
    Result<Question> createQuestion(@PathVariable long offeringId, @RequestBody QuestionInput input) {
        var actor = CurrentUser.require();
        access.requireMember(actor, offeringId);
        long id = insert(db.sql("""
                INSERT INTO interaction_question (offering_id, user_id, title, description, created_at_ms)
                VALUES (:offering, :user, :title, :description, :now)
                """).param("offering", offeringId).param("user", actor.userId())
                .param("title", requireText(input.title(), 128)).param("description", requireText(input.description(), 8000))
                .param("now", System.currentTimeMillis()));
        return Result.success(question(offeringId, id, false).view());
    }

    @GetMapping("/questions/{questionId}")
    Result<Question> getQuestion(@PathVariable long offeringId, @PathVariable long questionId) {
        access.requireMember(CurrentUser.require(), offeringId);
        return Result.success(question(offeringId, questionId, false).view());
    }

    @RequireRole(Role.TEACHER)
    @PutMapping("/questions/{questionId}/reply")
    @Transactional
    Result<Question> reply(@PathVariable long offeringId, @PathVariable long questionId, @RequestBody ReplyInput input) {
        var actor = CurrentUser.require();
        access.requireManager(actor, offeringId, true);
        var old = question(offeringId, questionId, true);
        String text = requireText(input.content(), 8000);
        if (text.equals(old.reply())) {
            return Result.success(old.view());
        }
        long now = System.currentTimeMillis();
        db.sql("UPDATE interaction_question SET reply = :reply, replied_by = :user, replied_at_ms = :now WHERE id = :id")
                .param("id", questionId).param("reply", text).param("user", actor.userId()).param("now", now).update();
        if (old.repliedAtMs() == null) {
            notifications.questionReplied(old.userId(), offeringId, questionId, old.title(), now);
        }
        return Result.success(question(offeringId, questionId, false).view());
    }

    @GetMapping("/faqs")
    Result<List<Faq>> faqs(@PathVariable long offeringId) {
        access.requireMember(CurrentUser.require(), offeringId);
        return Result.success(db.sql("""
                SELECT id, title, answer, sort_order AS sortOrder FROM interaction_faq
                WHERE offering_id = :offering ORDER BY sort_order, id
                """).param("offering", offeringId).query(Faq.class).list());
    }

    @RequireRole(Role.TEACHER)
    @PostMapping("/faqs")
    @Transactional
    Result<Faq> createFaq(@PathVariable long offeringId, @RequestBody FaqInput input) {
        return Result.success(saveFaq(offeringId, null, input));
    }

    @RequireRole(Role.TEACHER)
    @PutMapping("/faqs/{faqId}")
    @Transactional
    Result<Faq> updateFaq(@PathVariable long offeringId, @PathVariable long faqId, @RequestBody FaqInput input) {
        return Result.success(saveFaq(offeringId, faqId, input));
    }

    private Faq saveFaq(long offeringId, Long faqId, FaqInput input) {
        access.requireManager(CurrentUser.require(), offeringId, true);
        String title = requireText(input.title(), 128);
        String answer = requireText(input.answer(), 8000);
        int order = input.sortOrder() == null ? 0 : input.sortOrder();
        var sql = db.sql(faqId == null ? """
                INSERT INTO interaction_faq (offering_id, title, answer, sort_order)
                VALUES (:offering, :title, :answer, :order)
                """ : """
                UPDATE interaction_faq SET title = :title, answer = :answer, sort_order = :order
                WHERE id = :id AND offering_id = :offering
                """).param("offering", offeringId).param("title", title).param("answer", answer).param("order", order);
        if (faqId == null) {
            faqId = insert(sql);
        } else if (sql.param("id", faqId).update() == 0) {
            db.sql("SELECT id FROM interaction_faq WHERE id = :id AND offering_id = :offering")
                    .param("id", faqId).param("offering", offeringId).query(Long.class).optional()
                    .orElseThrow(() -> new BizException(BizCode.RESOURCE_NOT_FOUND));
        }
        return new Faq(faqId, title, answer, order);
    }

    private QuestionRow question(long offeringId, long id, boolean lock) {
        return db.sql("SELECT " + QUESTION_COLUMNS + QUESTION_SCOPE + " AND q.id = :id" + (lock ? " FOR UPDATE" : ""))
                .param("offering", offeringId).param("id", id).query(QuestionRow.class).optional()
                .orElseThrow(() -> new BizException(BizCode.RESOURCE_NOT_FOUND));
    }

    static String requireText(String text, int max) {
        if (text == null || text.isBlank() || text.length() > max) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        return text.strip();
    }

    static long insert(JdbcClient.StatementSpec statement) {
        var key = new GeneratedKeyHolder();
        statement.update(key, "id");
        return Objects.requireNonNull(key.getKey()).longValue();
    }

    enum Status { ALL, PENDING, ANSWERED }
    record QuestionInput(String title, String description) {}
    record ReplyInput(String content) {}
    record FaqInput(String title, String answer, Integer sortOrder) {}
    record Faq(long id, String title, String answer, int sortOrder) {}
    record Reply(String content, long teacherUserId, Instant repliedAt) {}
    record Question(long id, String title, String description, String authorName, Status status, Reply reply, Instant createdAt) {}
    record QuestionRow(long id, String title, String description, String reply, Long repliedBy, long userId,
                       String authorName, long createdAtMs, Long repliedAtMs) {
        Question view() {
            Reply answer = repliedAtMs == null ? null : new Reply(reply, repliedBy, Instant.ofEpochMilli(repliedAtMs));
            return new Question(id, title, description, authorName, answer == null ? Status.PENDING : Status.ANSWERED,
                    answer, Instant.ofEpochMilli(createdAtMs));
        }
    }
}
