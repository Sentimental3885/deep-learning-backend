package com.sentiexception.interaction;

import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.common.result.Page;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class Notifications {
    private final JdbcClient db;

    Notifications(JdbcClient db) {
        this.db = db;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void questionReplied(long userId, long offeringId, long questionId, String title, long now) {
        db.sql("""
                INSERT INTO interaction_notification (user_id, type, title, offering_id, question_id, created_at_ms)
                VALUES (:user, 'QUESTION_REPLIED', :title, :offering, :question, :now)
                """).param("user", userId).param("title", "课程答疑已回复：" + title).param("offering", offeringId)
                .param("question", questionId).param("now", now).update();
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void gradePublished(long userId, long offeringId, long assignmentId, long submissionId,
                               String assignmentTitle, long now) {
        db.sql("""
                INSERT INTO interaction_notification
                (user_id, type, title, offering_id, assignment_id, submission_id, created_at_ms)
                VALUES (:user, 'GRADE_PUBLISHED', :title, :offering, :assignment, :submission, :now)
                """).param("user", userId).param("title", "作业反馈已发布：" + assignmentTitle)
                .param("offering", offeringId).param("assignment", assignmentId).param("submission", submissionId)
                .param("now", now).update();
    }

    Page<Item> list(long userId, boolean unreadOnly, int page, int size) {
        long offset = Page.offset(page, size);
        String filter = """
                 FROM interaction_notification WHERE user_id = :user AND (NOT :unread OR read_at_ms IS NULL)
                """;
        long count = db.sql("SELECT COUNT(*)" + filter).param("user", userId)
                .param("unread", unreadOnly).query(Long.class).single();
        var items = db.sql("""
                SELECT id, type, title, offering_id, assignment_id, submission_id, question_id, created_at_ms, read_at_ms
                """ + filter + " ORDER BY id DESC LIMIT :size OFFSET :offset")
                .param("user", userId).param("unread", unreadOnly).param("size", size).param("offset", offset)
                .query((row, index) -> new Item(row.getLong("id"), row.getString("type"), row.getString("title"),
                        time(row.getObject("read_at_ms", Long.class)), Instant.ofEpochMilli(row.getLong("created_at_ms")),
                        new Target(row.getLong("offering_id"), row.getObject("assignment_id", Long.class),
                                row.getObject("submission_id", Long.class), row.getObject("question_id", Long.class))))
                .list();
        return new Page<>(items, count, page, size);
    }

    long unreadCount(long userId) {
        return db.sql("SELECT COUNT(*) FROM interaction_notification WHERE user_id = :user AND read_at_ms IS NULL")
                .param("user", userId).query(Long.class).single();
    }

    ReadReceipt read(long userId, long notificationId) {
        db.sql("""
                UPDATE interaction_notification SET read_at_ms = :now WHERE user_id = :user AND id = :id
                AND read_at_ms IS NULL
                """).param("user", userId).param("id", notificationId).param("now", System.currentTimeMillis()).update();
        long readAt = db.sql("SELECT read_at_ms FROM interaction_notification WHERE user_id = :user AND id = :id")
                .param("id", notificationId).param("user", userId).query(Long.class).optional()
                .orElseThrow(() -> new BizException(BizCode.RESOURCE_NOT_FOUND));
        return new ReadReceipt(notificationId, Instant.ofEpochMilli(readAt));
    }

    long readAll(long userId) {
        db.sql("UPDATE interaction_notification SET read_at_ms = :now WHERE user_id = :user AND read_at_ms IS NULL")
                .param("user", userId).param("now", System.currentTimeMillis()).update();
        return unreadCount(userId);
    }

    private static Instant time(Long value) {
        return value == null ? null : Instant.ofEpochMilli(value);
    }

    record Item(long id, String type, String title, Instant readAt, Instant createdAt, Target target) {}
    record Target(long offeringId, Long assignmentId, Long submissionId, Long questionId) {}
    record ReadReceipt(long id, Instant readAt) {}
}
