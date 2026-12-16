package com.sentiexception.assignment.mapper;

import com.sentiexception.assignment.domain.query.DownloadTarget;
import com.sentiexception.assignment.domain.query.SubmissionRow;
import com.sentiexception.framework.auth.LoginPrincipal;
import com.sentiexception.framework.jdbc.GeneratedIds;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class SubmissionMapper {
    private static final String SUBMISSION_COLUMNS = """
            s.id, s.assignment_id AS assignmentId, s.user_id AS userId, s.group_id AS groupId, s.client_request_id AS requestId,
            description, submitted_at_ms AS submittedMs
            """;
    private static final String SUBMISSIONS_SCOPE = " FROM coursework_submission s WHERE assignment_id = :assignment";
    private final JdbcClient db;

    public long insertSubmission(long assignmentId, long userId, Long groupId, String requestId,
                                 String description, long now) {
        return GeneratedIds.insert(db.sql("""
                INSERT INTO coursework_submission (assignment_id, user_id, group_id, client_request_id, description, submitted_at_ms)
                VALUES (:assignment, :user, :group, :request, :description, :now)
                """).param("assignment", assignmentId).param("user", userId).param("group", groupId)
                .param("request", requestId).param("description", description).param("now", now));
    }

    public int insertAttachment(long id, List<Long> uploads, int position) {
        return db.sql("""
                    INSERT INTO coursework_submission_file (submission_id, upload_id, position)
                    VALUES (:id, :upload, :position)
                    """).param("id", id).param("upload", uploads.get(position)).param("position", position).update();
    }

    public Optional<DownloadTarget> findDownloadTarget(long contextId, long uploadId) {
        return db.sql("""
                SELECT a.offering_id AS offeringId, s.user_id AS userId, s.group_id AS groupId FROM coursework_submission s
                JOIN coursework_assignment a ON a.id = s.assignment_id
                JOIN coursework_submission_file f ON f.submission_id = s.id
                WHERE s.id = :id AND f.upload_id = :upload
                """).param("id", contextId).param("upload", uploadId).query(DownloadTarget.class).optional();
    }

    public Optional<Integer> findMember(DownloadTarget target, LoginPrincipal actor) {
        return db.sql("SELECT 1 FROM coursework_group_member WHERE group_id = :group AND user_id = :user")
                        .param("group", target.groupId()).param("user", actor.userId()).query(Integer.class).optional();
    }

    public Optional<SubmissionRow> findMine(long assignmentId, long userId) {
        return db.sql("SELECT " + SUBMISSION_COLUMNS + """
                FROM coursework_submission s WHERE s.assignment_id = :assignment
                AND ((s.group_id IS NULL AND s.user_id = :user) OR EXISTS
                    (SELECT 1 FROM coursework_group_member m WHERE m.group_id = s.group_id AND m.user_id = :user))
                """).param("assignment", assignmentId).param("user", userId).query(SubmissionRow.class).optional();
    }

    public Optional<SubmissionRow> findGroup(long assignmentId, long groupId) {
        return db.sql("SELECT " + SUBMISSION_COLUMNS + """
                FROM coursework_submission s WHERE s.assignment_id = :assignment AND s.group_id = :group
                """).param("assignment", assignmentId).param("group", groupId).query(SubmissionRow.class).optional();
    }

    public Optional<SubmissionRow> findSubmission(long assignmentId, long submissionId) {
        return db.sql("SELECT " + SUBMISSION_COLUMNS + """
                FROM coursework_submission s WHERE assignment_id = :assignment AND id = :id
                """).param("assignment", assignmentId).param("id", submissionId).query(SubmissionRow.class).optional();
    }

    public List<Long> attachmentIds(long id) {
        return db.sql("SELECT upload_id FROM coursework_submission_file WHERE submission_id = :id ORDER BY position")
                .param("id", id).query(Long.class).list();
    }

    public Long countSubmissions(long assignmentId) {
        return db.sql("SELECT COUNT(*)" + SUBMISSIONS_SCOPE).param("assignment", assignmentId).query(Long.class).single();
    }

    public List<SubmissionRow> findSubmissions(long assignmentId, int size, long offset) {
        return db.sql("SELECT " + SUBMISSION_COLUMNS + SUBMISSIONS_SCOPE + " ORDER BY id DESC LIMIT :size OFFSET :offset")
                .param("assignment", assignmentId).param("size", size).param("offset", offset)
                .query(SubmissionRow.class).list();
    }
}
