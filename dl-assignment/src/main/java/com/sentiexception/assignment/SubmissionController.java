package com.sentiexception.assignment;

import com.sentiexception.academic.OfferingAccess;
import com.sentiexception.common.auth.Role;
import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.common.result.Page;
import com.sentiexception.common.result.Result;
import com.sentiexception.file.BusinessFiles;
import com.sentiexception.file.FileDownloadAccess;
import com.sentiexception.framework.auth.CurrentUser;
import com.sentiexception.framework.auth.LoginPrincipal;
import com.sentiexception.framework.auth.RequireRole;
import com.sentiexception.interaction.Notifications;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/academic/offerings/{offeringId}/assignments/{assignmentId}")
class SubmissionController implements FileDownloadAccess {
    private static final String SUBMISSION_COLUMNS = """
            s.id, s.assignment_id AS assignmentId, s.user_id AS userId, s.group_id AS groupId, s.client_request_id AS requestId,
            description, submitted_at_ms AS submittedMs
            """;
    private static final Set<String> ATTACHMENT_TYPES = Set.of(
            "application/pdf", "application/zip", "application/x-zip-compressed",
            "application/msword", "application/vnd.ms-excel", "application/vnd.ms-powerpoint",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            "application/vnd.openxmlformats-officedocument.presentationml.presentation");
    private final JdbcClient db;
    private final OfferingAccess access;
    private final BusinessFiles files;
    private final Notifications notifications;
    private final long maxFileBytes;

    SubmissionController(JdbcClient db, OfferingAccess access, BusinessFiles files, Notifications notifications,
                         @Value("${dl.assignment.max-file-bytes:20971520}") long maxFileBytes) {
        this.db = db;
        this.access = access;
        this.files = files;
        this.notifications = notifications;
        this.maxFileBytes = maxFileBytes;
    }

    @RequireRole(Role.STUDENT)
    @GetMapping("/my-submission")
    Result<Submission> mine(@PathVariable long offeringId, @PathVariable long assignmentId) {
        var actor = CurrentUser.require();
        access.requireMember(actor, offeringId);
        AssignmentController.require(db, offeringId, assignmentId, true, false);
        return Result.success(findMine(assignmentId, actor.userId()).map(row -> view(row, false)).orElse(null));
    }

    @RequireRole(Role.STUDENT)
    @PostMapping("/my-submission")
    @Transactional(isolation = Isolation.READ_COMMITTED)
    Result<Submission> submit(@PathVariable long offeringId, @PathVariable long assignmentId,
                              @RequestBody SubmissionInput input) {
        var actor = CurrentUser.require();
        access.requireMember(actor, offeringId);
        var assignment = AssignmentController.require(db, offeringId, assignmentId, true, true);
        if (assignment.type() != AssignmentController.Kind.INDIVIDUAL) {
            throw new BizException(BizCode.INVALID_REQUEST, "小组作业须由组长发起总提交");
        }
        List<Long> uploads = input.uploadIds() == null ? List.of() : input.uploadIds();
        return Result.success(save(actor.userId(), assignment, null, input.clientRequestId(),
                input.description(), uploads, Set.of()));
    }

    Submission save(long userId, AssignmentController.Assignment assignment, Long groupId, UUID clientRequestId,
                    String content, List<Long> uploads, Set<Long> sharedUploads) {
        String description = content == null ? "" : content.strip();
        if (clientRequestId == null || uploads.size() > 3 || AssignmentController.tooLong(description)
                || (description.isEmpty() && uploads.isEmpty())) {
            throw new BizException(BizCode.INVALID_REQUEST, "请提供提交说明或附件，附件最多三个");
        }
        String requestId = clientRequestId.toString();
        long assignmentId = assignment.id();
        var existing = groupId == null ? findMine(assignmentId, userId) : findGroup(assignmentId, groupId);
        if (existing.isPresent()) {
            var row = existing.get();
            if (row.requestId().equals(requestId) && row.description().equals(description)
                    && attachmentIds(row.id()).equals(uploads)) {
                return view(row, false);
            }
            throw new BizException(BizCode.BUSINESS_CONFLICT, "该作业已有正式提交");
        }
        long now = System.currentTimeMillis();
        if (now >= assignment.dueAtMs()) {
            throw new BizException(BizCode.SUBMISSION_CLOSED);
        }
        files.bind(userId, uploads, sharedUploads, this::validateAttachment);
        sharedUploads.forEach(id -> validateAttachment(files.attachment(id)));
        var key = new GeneratedKeyHolder();
        db.sql("""
                INSERT INTO coursework_submission (assignment_id, user_id, group_id, client_request_id, description, submitted_at_ms)
                VALUES (:assignment, :user, :group, :request, :description, :now)
                """).param("assignment", assignmentId).param("user", userId).param("group", groupId)
                .param("request", requestId).param("description", description).param("now", now).update(key, "id");
        long id = Objects.requireNonNull(key.getKey()).longValue();
        for (int position = 0; position < uploads.size(); position++) {
            db.sql("""
                    INSERT INTO coursework_submission_file (submission_id, upload_id, position)
                    VALUES (:id, :upload, :position)
                    """).param("id", id).param("upload", uploads.get(position)).param("position", position).update();
        }
        return view(new SubmissionRow(id, assignmentId, userId, groupId, requestId, description, now), false);
    }

    @RequireRole(Role.TEACHER)
    @GetMapping("/submissions")
    Result<Page<Submission>> list(@PathVariable long offeringId, @PathVariable long assignmentId,
                                  @RequestParam(defaultValue = "1") int page,
                                  @RequestParam(defaultValue = "20") int size) {
        access.requireTeacher(CurrentUser.require(), offeringId);
        AssignmentController.require(db, offeringId, assignmentId, false, false);
        long offset = Page.offset(page, size);
        String filter = " FROM coursework_submission s WHERE assignment_id = :assignment";
        long count = db.sql("SELECT COUNT(*)" + filter).param("assignment", assignmentId).query(Long.class).single();
        var items = db.sql("SELECT " + SUBMISSION_COLUMNS + filter + " ORDER BY id DESC LIMIT :size OFFSET :offset")
                .param("assignment", assignmentId).param("size", size).param("offset", offset)
                .query(SubmissionRow.class).list().stream().map(row -> view(row, true)).toList();
        return Result.success(new Page<>(items, count, page, size));
    }

    @RequireRole(Role.TEACHER)
    @GetMapping("/submissions/{submissionId}")
    Result<Submission> get(@PathVariable long offeringId, @PathVariable long assignmentId,
                            @PathVariable long submissionId) {
        access.requireTeacher(CurrentUser.require(), offeringId);
        AssignmentController.require(db, offeringId, assignmentId, false, false);
        return Result.success(view(requireSubmission(assignmentId, submissionId), true));
    }

    @RequireRole(Role.TEACHER)
    @PutMapping("/submissions/{submissionId}/grade")
    @Transactional
    Result<Feedback> draft(@PathVariable long offeringId, @PathVariable long assignmentId,
                           @PathVariable long submissionId, @RequestBody GradeInput input) {
        access.requireManager(CurrentUser.require(), offeringId, true);
        var assignment = AssignmentController.require(db, offeringId, assignmentId, true, true);
        requireSubmission(assignmentId, submissionId);
        if (input.score() == null || input.score().signum() < 0 || input.score().compareTo(assignment.maxScore()) > 0
                || !AssignmentController.scoreFits(input.score()) || AssignmentController.tooLong(input.comment())) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        Grade old = grade(submissionId);
        if (old != null && old.publishedAtMs() != null) {
            throw new BizException(BizCode.BUSINESS_CONFLICT, "已发布的评分不可编辑");
        }
        db.sql(old == null ? """
                INSERT INTO coursework_grade (submission_id, score, comment) VALUES (:id, :score, :comment)
                """ : "UPDATE coursework_grade SET score = :score, comment = :comment WHERE submission_id = :id")
                .param("id", submissionId).param("score", input.score()).param("comment", input.comment()).update();
        return Result.success(new Feedback(submissionId, input.score(), assignment.maxScore(), input.comment(), null));
    }

    @RequireRole(Role.TEACHER)
    @PostMapping("/submissions/{submissionId}/grade/publish")
    @Transactional
    Result<Feedback> publish(@PathVariable long offeringId, @PathVariable long assignmentId,
                             @PathVariable long submissionId) {
        access.requireManager(CurrentUser.require(), offeringId, true);
        var assignment = AssignmentController.require(db, offeringId, assignmentId, true, true);
        var submission = requireSubmission(assignmentId, submissionId);
        Grade grade = grade(submissionId);
        if (grade == null) {
            throw new BizException(BizCode.BUSINESS_CONFLICT, "请先保存评分草稿");
        }
        long now = grade.publishedAtMs() == null ? System.currentTimeMillis() : grade.publishedAtMs();
        if (grade.publishedAtMs() == null) {
            db.sql("UPDATE coursework_grade SET published_at_ms = :now WHERE submission_id = :id")
                    .param("now", now).param("id", submissionId).update();
            List<Long> recipients = submission.groupId() == null ? List.of(submission.userId())
                    : db.sql("SELECT user_id FROM coursework_group_member WHERE group_id = :group ORDER BY user_id")
                            .param("group", submission.groupId()).query(Long.class).list();
            for (long recipient : recipients) {
                notifications.gradePublished(recipient, offeringId, assignmentId, submissionId, assignment.title(), now);
            }
        }
        return Result.success(new Feedback(submissionId, grade.score(), assignment.maxScore(), grade.comment(),
                Instant.ofEpochMilli(now)));
    }

    @RequireRole(Role.STUDENT)
    @GetMapping("/my-feedback")
    Result<Feedback> feedback(@PathVariable long offeringId, @PathVariable long assignmentId) {
        var actor = CurrentUser.require();
        access.requireMember(actor, offeringId);
        var assignment = AssignmentController.require(db, offeringId, assignmentId, true, false);
        var submission = findMine(assignmentId, actor.userId());
        if (submission.isEmpty()) {
            return Result.success(null);
        }
        long id = submission.get().id();
        Grade grade = grade(id);
        return Result.success(grade == null || grade.publishedAtMs() == null ? null
                : new Feedback(id, grade.score(), assignment.maxScore(), grade.comment(),
                        Instant.ofEpochMilli(grade.publishedAtMs())));
    }

    @Override
    public String contextType() {
        return "SUBMISSION";
    }

    @Override
    public void requireAccess(LoginPrincipal actor, long contextId, long uploadId) {
        var target = db.sql("""
                SELECT a.offering_id AS offeringId, s.user_id AS userId, s.group_id AS groupId FROM coursework_submission s
                JOIN coursework_assignment a ON a.id = s.assignment_id
                JOIN coursework_submission_file f ON f.submission_id = s.id
                WHERE s.id = :id AND f.upload_id = :upload
                """).param("id", contextId).param("upload", uploadId).query(DownloadTarget.class).optional()
                .orElseThrow(() -> new BizException(BizCode.FILE_NOT_FOUND));
        if (actor.role() == Role.TEACHER) {
            access.requireTeacher(actor, target.offeringId());
        } else if (actor.role() == Role.STUDENT && (target.groupId() == null ? actor.userId() == target.userId()
                : db.sql("SELECT 1 FROM coursework_group_member WHERE group_id = :group AND user_id = :user")
                        .param("group", target.groupId()).param("user", actor.userId()).query(Integer.class).optional().isPresent())) {
            access.requireMember(actor, target.offeringId());
        } else {
            throw new BizException(BizCode.FILE_NOT_FOUND);
        }
    }

    private java.util.Optional<SubmissionRow> findMine(long assignmentId, long userId) {
        return db.sql("SELECT " + SUBMISSION_COLUMNS + """
                FROM coursework_submission s WHERE s.assignment_id = :assignment
                AND ((s.group_id IS NULL AND s.user_id = :user) OR EXISTS
                    (SELECT 1 FROM coursework_group_member m WHERE m.group_id = s.group_id AND m.user_id = :user))
                """).param("assignment", assignmentId).param("user", userId).query(SubmissionRow.class).optional();
    }

    java.util.Optional<SubmissionRow> findGroup(long assignmentId, long groupId) {
        return db.sql("SELECT " + SUBMISSION_COLUMNS + """
                FROM coursework_submission s WHERE s.assignment_id = :assignment AND s.group_id = :group
                """).param("assignment", assignmentId).param("group", groupId).query(SubmissionRow.class).optional();
    }

    private SubmissionRow requireSubmission(long assignmentId, long submissionId) {
        return db.sql("SELECT " + SUBMISSION_COLUMNS + """
                FROM coursework_submission s WHERE assignment_id = :assignment AND id = :id
                """).param("assignment", assignmentId).param("id", submissionId).query(SubmissionRow.class).optional()
                .orElseThrow(() -> new BizException(BizCode.RESOURCE_NOT_FOUND));
    }

    private List<Long> attachmentIds(long id) {
        return db.sql("SELECT upload_id FROM coursework_submission_file WHERE submission_id = :id ORDER BY position")
                .param("id", id).query(Long.class).list();
    }

    private Grade grade(long id) {
        return db.sql("SELECT score, comment, published_at_ms AS publishedAtMs FROM coursework_grade WHERE submission_id = :id")
                .param("id", id).query(Grade.class).optional().orElse(null);
    }

    Submission view(SubmissionRow row, boolean forTeacher) {
        Grade grade = forTeacher ? grade(row.id()) : null;
        String gradeStatus = grade == null ? "UNSCORED" : grade.publishedAtMs() == null ? "DRAFT" : "PUBLISHED";
        var attachments = attachmentIds(row.id()).stream().map(files::attachment).toList();
        return new Submission(row.id(), row.assignmentId(), row.userId(), row.groupId(), row.description(), attachments,
                Instant.ofEpochMilli(row.submittedMs()), forTeacher ? gradeStatus : null, grade == null ? null
                        : new GradeDetails(grade.score(), grade.comment(), grade.publishedAtMs() == null ? null
                        : Instant.ofEpochMilli(grade.publishedAtMs())));
    }

    private void validateAttachment(BusinessFiles.Attachment file) {
        if (file.fileSize() > maxFileBytes
                || (!file.mimeType().startsWith("image/") && !ATTACHMENT_TYPES.contains(file.mimeType()))) {
            throw new BizException(BizCode.FILE_UPLOAD_INVALID_REQUEST, "作业附件类型或大小不符合要求");
        }
    }

    record SubmissionInput(UUID clientRequestId, String description, List<Long> uploadIds) {}
    record SubmissionRow(long id, long assignmentId, long userId, Long groupId, String requestId, String description, long submittedMs) {}
    record Submission(long id, long assignmentId, long submitterUserId, Long groupId, String description,
                      List<BusinessFiles.Attachment> attachments, Instant submittedAt, String gradeStatus,
                      GradeDetails grade) {}
    record GradeInput(BigDecimal score, String comment) {}
    record Grade(BigDecimal score, String comment, Long publishedAtMs) {}
    record GradeDetails(BigDecimal score, String comment, Instant publishedAt) {}
    record Feedback(long submissionId, BigDecimal score, BigDecimal maxScore, String comment, Instant publishedAt) {}
    record DownloadTarget(long offeringId, long userId, Long groupId) {}
}
