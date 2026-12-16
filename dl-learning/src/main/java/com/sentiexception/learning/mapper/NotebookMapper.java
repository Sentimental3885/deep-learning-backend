package com.sentiexception.learning.mapper;

import com.sentiexception.framework.auth.LoginPrincipal;
import com.sentiexception.learning.domain.dto.NotebookDTO;
import com.sentiexception.learning.domain.vo.NotebookVO;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class NotebookMapper {
    private final JdbcClient db;

    public Long countNotebooks(long user) {
        return db.sql("SELECT COUNT(*) FROM learning_notebook WHERE user_id = :user")
                .param("user", user).query(Long.class).single();
    }

    public List<NotebookVO> findNotebooks(long user, int size, long offset) {
        return notebookQuery("""
                 WHERE b.user_id = :user ORDER BY b.id DESC LIMIT :size OFFSET :offset
                """).param("user", user).param("size", size).param("offset", offset).query(NotebookVO.class).list();
    }

    public int insertNotebook(LoginPrincipal actor, NotebookDTO input) {
        return db.sql("""
                INSERT INTO learning_notebook (user_id, offering_id) VALUES (:user, :offering)
                ON DUPLICATE KEY UPDATE id = id
                """).param("user", actor.userId()).param("offering", input.offeringId()).update();
    }

    public NotebookVO findNotebook(LoginPrincipal actor, NotebookDTO input) {
        return notebookQuery(" WHERE b.user_id = :user AND b.offering_id = :offering")
                .param("user", actor.userId()).param("offering", input.offeringId()).query(NotebookVO.class).single();
    }

    public Optional<Long> findNotebookId(long notebookId, long userId) {
        return db.sql("SELECT id FROM learning_notebook WHERE id = :id AND user_id = :user")
                .param("id", notebookId).param("user", userId).query(Long.class).optional();
    }

    private JdbcClient.StatementSpec notebookQuery(String suffix) {
        return db.sql("""
                SELECT b.id, b.offering_id AS offeringId, c.name AS courseName,
                       (SELECT COUNT(*) FROM learning_note n WHERE n.notebook_id = b.id) AS noteCount
                FROM learning_notebook b JOIN academic_offering o ON o.id = b.offering_id
                JOIN academic_course c ON c.id = o.course_id
                """ + suffix);
    }
}
