package com.sentiexception.file.mapper;

import com.sentiexception.file.domain.query.StoredFile;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class BusinessFileMapper {
    private static final String FILE_DETAILS = """
            SELECT u.id AS uploadId, u.original_filename AS filename, a.mime_type AS mimeType,
                   a.file_size AS fileSize, a.object_key AS objectKey
            FROM file_upload u JOIN file_asset a ON a.id = u.asset_id
            WHERE u.id = :id AND u.delete_time IS NULL AND a.status = 0
            """;
    private final JdbcClient db;

    public int bind(long id, long userId) {
        return db.sql("""
                    UPDATE file_upload SET status = 1 WHERE id = :id AND user_id = :user
                    AND status = 0 AND delete_time IS NULL
                    """).param("id", id).param("user", userId).update();
    }

    public int release(long uploadId) {
        return db.sql("UPDATE file_upload SET status = 0 WHERE id = :id AND status = 1")
                .param("id", uploadId).update();
    }

    public int deleteDraft(long id, long userId) {
        return db.sql("""
                UPDATE file_upload SET status = 2, delete_time = CURRENT_TIMESTAMP
                WHERE id = :id AND user_id = :user AND status = 0 AND delete_time IS NULL
                """).param("id", id).param("user", userId).update();
    }

    public Optional<Integer> findStatus(long id, long userId) {
        return db.sql("SELECT status FROM file_upload WHERE id = :id AND user_id = :user")
                .param("id", id).param("user", userId).query(Integer.class).optional();
    }

    public Optional<StoredFile> findAttached(long id) {
        return db.sql(FILE_DETAILS + " AND u.status = 1").param("id", id).query(StoredFile.class)
                .optional();
    }
}
