package com.sentiexception.learning;

import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.common.result.Page;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
class StudentTodos {
    private static final String SELECT = "SELECT id, content, completed, created_at_ms FROM learning_todo WHERE user_id = :user";
    private final JdbcClient db;

    StudentTodos(JdbcClient db) {
        this.db = db;
    }

    TodoPage list(long user, int page, int size) {
        long offset = Page.offset(page, size);
        var items = items(user, offset, size);
        long total = db.sql("SELECT COUNT(*) FROM learning_todo WHERE user_id = :user")
                .param("user", user).query(Long.class).single();
        return new TodoPage(items, total, page, size, incomplete(user));
    }

    List<Todo> items(long user, long offset, int size) {
        return db.sql(SELECT + " ORDER BY completed, id DESC LIMIT :size OFFSET :offset")
                .param("user", user).param("size", size).param("offset", offset)
                .query(StudentTodos::read).list();
    }

    long incomplete(long user) {
        return db.sql("SELECT COUNT(*) FROM learning_todo WHERE user_id = :user AND completed = FALSE")
                .param("user", user).query(Long.class).single();
    }

    Todo create(long user, String content) {
        long now = System.currentTimeMillis();
        long id = LearningCenterController.insert(db.sql("""
                INSERT INTO learning_todo (user_id, content, created_at_ms) VALUES (:user, :content, :now)
                """).param("user", user).param("content", content).param("now", now));
        return new Todo(id, content, false, Instant.ofEpochMilli(now));
    }

    @Transactional
    Changed update(long user, long id, boolean completed) {
        db.sql("UPDATE learning_todo SET completed = :completed WHERE id = :id AND user_id = :user")
                .param("id", id).param("user", user).param("completed", completed).update();
        var todo = db.sql(SELECT + " AND id = :id").param("user", user).param("id", id)
                .query(StudentTodos::read).optional().orElseThrow(() -> new BizException(BizCode.RESOURCE_NOT_FOUND));
        return new Changed(todo, incomplete(user));
    }

    private static Todo read(java.sql.ResultSet row, int index) throws java.sql.SQLException {
        return new Todo(row.getLong("id"), row.getString("content"), row.getBoolean("completed"),
                Instant.ofEpochMilli(row.getLong("created_at_ms")));
    }

    record Todo(long id, String content, boolean completed, Instant createdAt) {}
    record Changed(Todo todo, long incompleteCount) {}
    record TodoPage(List<Todo> items, long total, int page, int size, long incompleteCount) {}
}
