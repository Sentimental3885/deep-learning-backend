package com.sentiexception.learning.mapper;

import com.sentiexception.framework.jdbc.GeneratedIds;
import com.sentiexception.learning.domain.dto.NoteDTO;
import com.sentiexception.learning.domain.query.NoteRow;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class NoteMapper {
    private final JdbcClient db;
    private static final String NOTE_COLUMNS = "id, title, content, starred, version, updated_at_ms AS updatedAtMs";

    private static final String NOTES_SCOPE = " FROM learning_note WHERE notebook_id = :book";

    public Long countNotes(long notebookId) {
        return db.sql("SELECT COUNT(*)" + NOTES_SCOPE).param("book", notebookId).query(Long.class).single();
    }

    public List<NoteRow> findNotes(long notebookId, int size, long offset) {
        return db.sql("SELECT " + NOTE_COLUMNS + NOTES_SCOPE + " ORDER BY starred DESC, updated_at_ms DESC, id DESC LIMIT :size OFFSET :offset")
                .param("book", notebookId).param("size", size).param("offset", offset)
                .query(NoteRow.class).list();
    }

    public long insertNote(long notebookId, NoteDTO input, long now, String title) {
        return GeneratedIds.insert(noteParameters(db.sql("""
                INSERT INTO learning_note (notebook_id, title, content, updated_at_ms)
                VALUES (:book, :title, :content, :now)
                """), notebookId, input, title, now));
    }

    public int updateNote(long notebookId, NoteDTO input, long noteId, String title) {
        return noteParameters(db.sql("""
                UPDATE learning_note SET title = :title, content = :content, starred = :starred,
                       updated_at_ms = :now, version = version + 1
                WHERE notebook_id = :book AND id = :id AND version = :version
                """), notebookId, input, title, System.currentTimeMillis()).param("id", noteId)
                .param("version", input.version()).param("starred", input.starred()).update();
    }

    public Optional<NoteRow> findNote(long notebookId, long noteId) {
        return db.sql("SELECT " + NOTE_COLUMNS + " FROM learning_note WHERE notebook_id = :book AND id = :id")
                .param("book", notebookId).param("id", noteId).query(NoteRow.class).optional();
    }

    private static JdbcClient.StatementSpec noteParameters(JdbcClient.StatementSpec sql, long notebookId,
                                                           NoteDTO input, String title, long now) {
        return sql.param("book", notebookId).param("title", title)
                .param("content", input.content()).param("now", now);
    }
}
