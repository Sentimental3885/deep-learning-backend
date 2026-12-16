package com.sentiexception.interaction.mapper;

import com.sentiexception.framework.auth.LoginPrincipal;
import com.sentiexception.framework.jdbc.GeneratedIds;
import com.sentiexception.interaction.domain.enums.QuestionStatus;
import com.sentiexception.interaction.domain.query.QuestionRow;
import com.sentiexception.interaction.domain.vo.FaqVO;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class CourseDiscussionMapper {
    private static final String QUESTION_COLUMNS = """
            q.id, q.title, q.description, q.reply, q.replied_by AS repliedBy, q.user_id AS userId,
            COALESCE(s.name, u.stid) AS authorName, q.created_at_ms AS createdAtMs, q.replied_at_ms AS repliedAtMs
            """;
    private static final String QUESTION_SCOPE = """
             FROM interaction_question q JOIN `user` u ON u.id = q.user_id LEFT JOIN student s ON s.user_id = q.user_id
             WHERE q.offering_id = :offering
            """;
    private final JdbcClient db;

    public long insertQuestion(long offeringId, LoginPrincipal actor, String title, String description) {
        return GeneratedIds.insert(db.sql("""
                INSERT INTO interaction_question (offering_id, user_id, title, description, created_at_ms)
                VALUES (:offering, :user, :title, :description, :now)
                """).param("offering", offeringId).param("user", actor.userId())
                .param("title", title).param("description", description)
                .param("now", System.currentTimeMillis()));
    }

    public int reply(long questionId, String text, LoginPrincipal actor, long now) {
        return db.sql("UPDATE interaction_question SET reply = :reply, replied_by = :user, replied_at_ms = :now WHERE id = :id")
                .param("id", questionId).param("reply", text).param("user", actor.userId()).param("now", now).update();
    }

    public List<FaqVO> findFaqs(long offeringId) {
        return db.sql("""
                SELECT id, title, answer, sort_order AS sortOrder FROM interaction_faq
                WHERE offering_id = :offering ORDER BY sort_order, id
                """).param("offering", offeringId).query(FaqVO.class).list();
    }

    public long saveFaq(Long faqId, long offeringId, String title, String answer, int order) {
        var statement = db.sql(faqId == null ? """
                INSERT INTO interaction_faq (offering_id, title, answer, sort_order)
                VALUES (:offering, :title, :answer, :order)
                """ : """
                UPDATE interaction_faq SET title = :title, answer = :answer, sort_order = :order
                WHERE id = :id AND offering_id = :offering
                """).param("offering", offeringId).param("title", title).param("answer", answer).param("order", order);
        if (faqId == null) {
            return GeneratedIds.insert(statement);
        }
        return statement.param("id", faqId).update();
    }

    public Optional<Long> findFaq(Long faqId, long offeringId) {
        return db.sql("SELECT id FROM interaction_faq WHERE id = :id AND offering_id = :offering")
                    .param("id", faqId).param("offering", offeringId).query(Long.class).optional();
    }

    public Optional<QuestionRow> findQuestion(boolean lock, long offeringId, long id) {
        return db.sql("SELECT " + QUESTION_COLUMNS + QUESTION_SCOPE + " AND q.id = :id" + (lock ? " FOR UPDATE" : ""))
                .param("offering", offeringId).param("id", id).query(QuestionRow.class).optional();
    }

    private static String questionScope(QuestionStatus status) {
        return QUESTION_SCOPE + switch (status == null ? QuestionStatus.ALL : status) {
            case PENDING -> " AND q.replied_at_ms IS NULL";
            case ANSWERED -> " AND q.replied_at_ms IS NOT NULL";
            case ALL -> "";
        };
    }

    public Long countQuestions(QuestionStatus status, long offeringId) {
        return db.sql("SELECT COUNT(*)" + questionScope(status)).param("offering", offeringId).query(Long.class).single();
    }

    public List<QuestionRow> findQuestions(QuestionStatus status, long offeringId, int size, long offset) {
        return db.sql("SELECT " + QUESTION_COLUMNS + questionScope(status) + " ORDER BY q.id DESC LIMIT :size OFFSET :offset")
                .param("offering", offeringId).param("size", size).param("offset", offset).query(QuestionRow.class)
                .list();
    }
}
