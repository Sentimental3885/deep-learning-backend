package com.sentiexception.learning.mapper;

import com.sentiexception.framework.jdbc.GeneratedIds;
import com.sentiexception.learning.domain.vo.TodoVO;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class TodoMapper {
    private static final String SELECT = "SELECT id, content, completed, created_at_ms FROM learning_todo WHERE user_id = :user";
    private final JdbcClient db;

    public Long countTodos(long user) {
        return db.sql("SELECT COUNT(*) FROM learning_todo WHERE user_id = :user")
                .param("user", user).query(Long.class).single();
    }

    public List<TodoVO> findTodos(long user, int size, long offset) {
        return db.sql(SELECT + " ORDER BY completed, id DESC LIMIT :size OFFSET :offset")
                .param("user", user).param("size", size).param("offset", offset)
                .query(TodoMapper::read).list();
    }

    public Long countIncomplete(long user) {
        return db.sql("SELECT COUNT(*) FROM learning_todo WHERE user_id = :user AND completed = FALSE")
                .param("user", user).query(Long.class).single();
    }

    public long insertTodo(long user, String content, long now) {
        return GeneratedIds.insert(db.sql("""
                INSERT INTO learning_todo (user_id, content, created_at_ms) VALUES (:user, :content, :now)
                """).param("user", user).param("content", content).param("now", now));
    }

    public int updateTodo(long id, long user, boolean completed) {
        return db.sql("UPDATE learning_todo SET completed = :completed WHERE id = :id AND user_id = :user")
                .param("id", id).param("user", user).param("completed", completed).update();
    }

    public Optional<TodoVO> findTodo(long user, long id) {
        return db.sql(SELECT + " AND id = :id").param("user", user).param("id", id)
                .query(TodoMapper::read).optional();
    }

    private static TodoVO read(java.sql.ResultSet row, int index) throws java.sql.SQLException {
        return new TodoVO(row.getLong("id"), row.getString("content"), row.getBoolean("completed"),
                Instant.ofEpochMilli(row.getLong("created_at_ms")));
    }
}
