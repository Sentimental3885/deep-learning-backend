package com.sentiexception.interaction.mapper;

import com.sentiexception.interaction.domain.vo.NotificationTargetVO;
import com.sentiexception.interaction.domain.vo.NotificationVO;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class NotificationMapper {

    private static final String NOTIFICATIONS_SCOPE = """
                 FROM interaction_notification WHERE user_id = :user AND (NOT :unread OR read_at_ms IS NULL)
                """;
    private final JdbcClient db;

    public int insertReplyNotification(long userId, String title, long offeringId, long questionId, long now) {
        return db.sql("""
                INSERT INTO interaction_notification (user_id, type, title, offering_id, question_id, created_at_ms)
                VALUES (:user, 'QUESTION_REPLIED', :title, :offering, :question, :now)
                """).param("user", userId).param("title", "课程答疑已回复：" + title).param("offering", offeringId)
                .param("question", questionId).param("now", now).update();
    }

    public int insertGradeNotification(long userId, String assignmentTitle, long offeringId, long assignmentId,
                                       long submissionId, long now) {
        return db.sql("""
                INSERT INTO interaction_notification
                (user_id, type, title, offering_id, assignment_id, submission_id, created_at_ms)
                VALUES (:user, 'GRADE_PUBLISHED', :title, :offering, :assignment, :submission, :now)
                """).param("user", userId).param("title", "作业反馈已发布：" + assignmentTitle)
                .param("offering", offeringId).param("assignment", assignmentId).param("submission", submissionId)
                .param("now", now).update();
    }

    public Long unreadCount(long userId) {
        return db.sql("SELECT COUNT(*) FROM interaction_notification WHERE user_id = :user AND read_at_ms IS NULL")
                .param("user", userId).query(Long.class).single();
    }

    public int markRead(long userId, long notificationId) {
        return db.sql("""
                UPDATE interaction_notification SET read_at_ms = :now WHERE user_id = :user AND id = :id
                AND read_at_ms IS NULL
                """).param("user", userId).param("id", notificationId).param("now", System.currentTimeMillis()).update();
    }

    public Optional<Long> findReadTime(long notificationId, long userId) {
        return db.sql("SELECT read_at_ms FROM interaction_notification WHERE user_id = :user AND id = :id")
                .param("id", notificationId).param("user", userId).query(Long.class).optional();
    }

    public int markAllRead(long userId) {
        return db.sql("UPDATE interaction_notification SET read_at_ms = :now WHERE user_id = :user AND read_at_ms IS NULL")
                .param("user", userId).param("now", System.currentTimeMillis()).update();
    }

    private static Instant time(Long value) {
        return value == null ? null : Instant.ofEpochMilli(value);
    }

    public Long countNotifications(long userId, boolean unreadOnly) {
        return db.sql("SELECT COUNT(*)" + NOTIFICATIONS_SCOPE).param("user", userId)
                .param("unread", unreadOnly).query(Long.class).single();
    }

    public List<NotificationVO> findNotifications(long userId, boolean unreadOnly, int size, long offset) {
        return db.sql("""
                SELECT id, type, title, offering_id, assignment_id, submission_id, question_id, created_at_ms, read_at_ms
                """ + NOTIFICATIONS_SCOPE + " ORDER BY id DESC LIMIT :size OFFSET :offset")
                .param("user", userId).param("unread", unreadOnly).param("size", size).param("offset", offset)
                .query((row, index) -> new NotificationVO(row.getLong("id"), row.getString("type"), row.getString("title"),
                        time(row.getObject("read_at_ms", Long.class)), Instant.ofEpochMilli(row.getLong("created_at_ms")),
                        new NotificationTargetVO(row.getLong("offering_id"), row.getObject("assignment_id", Long.class),
                                row.getObject("submission_id", Long.class), row.getObject("question_id", Long.class))))
                .list();
    }
}
