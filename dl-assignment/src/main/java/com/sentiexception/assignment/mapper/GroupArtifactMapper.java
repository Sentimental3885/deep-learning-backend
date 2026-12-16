package com.sentiexception.assignment.mapper;

import com.sentiexception.assignment.domain.dto.ArtifactDTO;
import com.sentiexception.assignment.domain.query.ArtifactRow;
import com.sentiexception.framework.jdbc.GeneratedIds;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class GroupArtifactMapper {
    private final JdbcClient db;
    private static final String ARTIFACTS_SCOPE = " FROM coursework_group_artifact WHERE group_id = :group";

    public Long countArtifacts(long groupId) {
        return db.sql("SELECT COUNT(*)" + ARTIFACTS_SCOPE).param("group", groupId).query(Long.class).single();
    }

    public List<ArtifactRow> findArtifacts(long groupId, int size, long offset) {
        return db.sql("""
                SELECT id, task_id AS taskId, uploader_user_id AS uploaderUserId, upload_id AS uploadId, created_at_ms AS createdAtMs
                """ + ARTIFACTS_SCOPE + " ORDER BY id DESC LIMIT :size OFFSET :offset").param("group", groupId).param("size", size)
                .param("offset", offset).query(ArtifactRow.class).list();
    }

    public long insertArtifact(long groupId, ArtifactDTO input, long user, long now) {
        return GeneratedIds.insert(db.sql("""
                INSERT INTO coursework_group_artifact (group_id, task_id, uploader_user_id, upload_id, created_at_ms)
                VALUES (:group, :task, :user, :upload, :now)
                """).param("group", groupId).param("task", input.taskId()).param("user", user)
                .param("upload", input.uploadId()).param("now", now));
    }
}
