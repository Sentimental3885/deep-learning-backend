package com.sentiexception.ai;

import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.Types;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

@Repository
class AiConversationStore {
    private static final String TURN_COLUMNS =
            "id, client_request_id, question, answer, model, created_at_ms, updated_at_ms";
    private static final RowMapper<Turn> TURN_MAPPER = (row, index) -> new Turn(
            row.getLong("id"), row.getString("client_request_id"), row.getString("question"),
            row.getString("answer"), row.getString("model"), Status.valueOf(row.getString("status")),
            Instant.ofEpochMilli(row.getLong("created_at_ms")), Instant.ofEpochMilli(row.getLong("updated_at_ms")));

    private final JdbcClient db;

    AiConversationStore(JdbcClient db) {
        this.db = db;
    }

    Conversation create(long userId, Instant now) {
        var key = new GeneratedKeyHolder();
        db.sql("""
                INSERT INTO ai_conversation (user_id, created_at_ms, updated_at_ms)
                VALUES (:userId, :now, :now)
                """).param("userId", userId).param("now", now.toEpochMilli()).update(key, "id");
        return new Conversation(Objects.requireNonNull(key.getKey()).longValue(), "新对话", now, now);
    }

    List<Conversation> conversations(long userId, long beforeId, int limit) {
        return db.sql("""
                SELECT id, COALESCE(title, '新对话') AS title, created_at_ms, updated_at_ms
                FROM ai_conversation WHERE user_id = :userId AND id < :beforeId
                ORDER BY id DESC LIMIT :limit
                """).param("userId", userId).param("beforeId", beforeId).param("limit", limit)
                .query((row, index) -> new Conversation(row.getLong("id"), row.getString("title"),
                        Instant.ofEpochMilli(row.getLong("created_at_ms")),
                        Instant.ofEpochMilli(row.getLong("updated_at_ms")))).list();
    }

    boolean owns(long userId, long conversationId, boolean lock) {
        String sql = "SELECT id FROM ai_conversation WHERE id = :id AND user_id = :userId";
        return db.sql(lock ? sql + " FOR UPDATE" : sql).param("id", conversationId).param("userId", userId)
                .query(Long.class).optional().isPresent();
    }

    List<Turn> history(long conversationId, long beforeId, int limit, long now) {
        return db.sql("SELECT " + TURN_COLUMNS + """
                , CASE WHEN status = 'PENDING' AND pending_until_ms <= :now THEN 'FAILED' ELSE status END AS status
                FROM ai_turn WHERE conversation_id = :id AND id < :beforeId ORDER BY id DESC LIMIT :limit
                """).param("id", conversationId).param("beforeId", beforeId).param("limit", limit)
                .param("now", now).query(TURN_MAPPER).list();
    }

    List<Turn> context(long conversationId, long beforeId, int limit) {
        return db.sql("SELECT " + TURN_COLUMNS + """
                , status FROM ai_turn WHERE conversation_id = :id AND id < :beforeId AND status = 'COMPLETED'
                ORDER BY id DESC LIMIT :limit
                """).param("id", conversationId).param("beforeId", beforeId).param("limit", limit)
                .query(TURN_MAPPER).list();
    }

    Optional<Turn> findTurn(long conversationId, String requestId) {
        return db.sql("SELECT " + TURN_COLUMNS + """
                , status FROM ai_turn WHERE conversation_id = :id AND client_request_id = :requestId
                """).param("id", conversationId).param("requestId", requestId).query(TURN_MAPPER).optional();
    }

    void expirePending(long conversationId, long now) {
        db.sql("""
                UPDATE ai_turn SET status = 'FAILED', attempt_id = NULL, pending_until_ms = NULL, updated_at_ms = :now
                WHERE conversation_id = :id AND status = 'PENDING' AND pending_until_ms <= :now
                """).param("id", conversationId).param("now", now).update();
    }

    boolean hasPending(long conversationId) {
        return db.sql("SELECT id FROM ai_turn WHERE conversation_id = :id AND status = 'PENDING' LIMIT 1")
                .param("id", conversationId).query(Long.class).optional().isPresent();
    }

    void startTurn(long conversationId, String requestId, String question, String attemptId, long deadline, long now) {
        db.sql("""
                INSERT INTO ai_turn (conversation_id, client_request_id, question, status,
                                     attempt_id, pending_until_ms, created_at_ms, updated_at_ms)
                VALUES (:id, :requestId, :question, 'PENDING', :attemptId, :deadline, :now, :now)
                """).param("id", conversationId).param("requestId", requestId).param("question", question)
                .param("attemptId", attemptId).param("deadline", deadline).param("now", now).update();
    }

    void retryTurn(long turnId, String attemptId, long deadline, long now) {
        db.sql("""
                UPDATE ai_turn SET status = 'PENDING', attempt_id = :attemptId, pending_until_ms = :deadline,
                                   updated_at_ms = :now WHERE id = :id
                """).param("id", turnId).param("attemptId", attemptId).param("deadline", deadline)
                .param("now", now).update();
    }

    boolean finishTurn(long turnId, String attemptId, String answer, String model, long now) {
        return db.sql("""
                UPDATE ai_turn SET status = :status, answer = :answer, model = :model, attempt_id = NULL,
                                   pending_until_ms = NULL, updated_at_ms = :now
                WHERE id = :id AND attempt_id = :attemptId
                """).param("id", turnId).param("attemptId", attemptId).param("now", now)
                .param("status", answer == null ? Status.FAILED.name() : Status.COMPLETED.name())
                .param("answer", answer, Types.LONGVARCHAR).param("model", model, Types.VARCHAR).update() == 1;
    }

    void touch(long conversationId, String title, long now) {
        db.sql("UPDATE ai_conversation SET title = COALESCE(title, :title), updated_at_ms = :now WHERE id = :id")
                .param("id", conversationId).param("title", title, Types.VARCHAR).param("now", now).update();
    }

    record Conversation(long id, String title, Instant createdAt, Instant updatedAt) {
    }

    enum Status {
        PENDING, COMPLETED, FAILED
    }

    record Turn(long id, String clientRequestId, String question, String answer, String model,
                Status status, Instant createdAt, Instant updatedAt) {
    }
}
