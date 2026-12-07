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
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/academic/offerings/{offeringId}/assignments/{assignmentId}")
class GroupCourseworkController implements FileDownloadAccess {
    private static final String GROUP_COLUMNS = "id, name, leader_user_id AS leaderUserId";
    private static final String GROUP_SCOPE = "/groups/{groupId}";
    private final JdbcClient db;
    private final OfferingAccess access;
    private final SubmissionController submissions;
    private final BusinessFiles files;

    GroupCourseworkController(JdbcClient db, OfferingAccess access, SubmissionController submissions, BusinessFiles files) {
        this.db = db;
        this.access = access;
        this.submissions = submissions;
        this.files = files;
    }

    @GetMapping("/groups")
    Result<List<GroupSummary>> groups(@PathVariable long offeringId, @PathVariable long assignmentId) {
        access.requireTeacher(CurrentUser.require(), offeringId);
        assignment(offeringId, assignmentId, false, false);
        var groups = db.sql("SELECT " + GROUP_COLUMNS + " FROM coursework_group WHERE assignment_id = :id ORDER BY id")
                .param("id", assignmentId).query(Group.class).list();
        return Result.success(groups.stream().map(row -> summary(assignmentId, row)).toList());
    }

    @PostMapping("/groups")
    @Transactional(isolation = Isolation.READ_COMMITTED)
    Result<GroupSummary> create(@PathVariable long offeringId, @PathVariable long assignmentId, @RequestBody Named input) {
        teacherWrite(offeringId, assignmentId);
        String name = checkedTitle(input.name());
        try {
            long id = insert(db.sql("INSERT INTO coursework_group (assignment_id, name) VALUES (:id, :name)")
                    .param("id", assignmentId).param("name", name));
            return Result.success(summary(assignmentId, new Group(id, name, null)));
        } catch (DuplicateKeyException duplicate) {
            throw new BizException(BizCode.BUSINESS_CONFLICT, "小组名称已存在");
        }
    }

    @PutMapping(GROUP_SCOPE + "/members/{userId}")
    @Transactional(isolation = Isolation.READ_COMMITTED)
    Result<GroupSummary> addMember(@PathVariable long offeringId, @PathVariable long assignmentId,
                                    @PathVariable long groupId, @PathVariable long userId) {
        teacherWrite(offeringId, assignmentId);
        Group group = group(assignmentId, groupId);
        if (member(groupId, userId)) {
            return Result.success(summary(assignmentId, group));
        }
        if (submissions.findGroup(assignmentId, groupId).isPresent()) {
            throw new BizException(BizCode.BUSINESS_CONFLICT, "正式提交后小组成员已锁定");
        }
        boolean enrolled = db.sql("""
                SELECT 1 FROM academic_enrollment e JOIN `user` u ON u.id = e.user_id
                WHERE e.offering_id = :offering AND e.user_id = :user AND u.role = 3 AND u.status = 0
                """).param("offering", offeringId).param("user", userId).query(Integer.class).optional().isPresent();
        if (!enrolled) {
            throw new BizException(BizCode.RESOURCE_NOT_FOUND);
        }
        try {
            db.sql("""
                    INSERT INTO coursework_group_member (assignment_id, group_id, user_id) VALUES (:assignment, :group, :user)
                    """).param("assignment", assignmentId).param("group", groupId).param("user", userId).update();
        } catch (DuplicateKeyException duplicate) {
            throw new BizException(BizCode.BUSINESS_CONFLICT, "学生已加入该作业的其他小组");
        }
        if (group.leaderUserId() == null) {
            updateLeader(groupId, userId);
        }
        return Result.success(summary(assignmentId, group(assignmentId, groupId)));
    }

    @GetMapping("/my-group")
    Result<GroupSummary> mine(@PathVariable long offeringId, @PathVariable long assignmentId) {
        var actor = CurrentUser.require();
        requireStudent(actor, offeringId);
        assignment(offeringId, assignmentId, true, false);
        return Result.success(db.sql("""
                SELECT group_id FROM coursework_group_member WHERE assignment_id = :id AND user_id = :user
                """).param("id", assignmentId).param("user", actor.userId()).query(Long.class).optional()
                .map(id -> summary(assignmentId, group(assignmentId, id))).orElse(null));
    }

    @GetMapping(GROUP_SCOPE + "/tasks")
    Result<List<Task>> tasks(@PathVariable long offeringId, @PathVariable long assignmentId, @PathVariable long groupId) {
        workspace(offeringId, assignmentId, groupId, true, false);
        return Result.success(db.sql("""
                SELECT id, title, assignee_user_id AS assigneeUserId, status FROM coursework_group_task
                WHERE group_id = :group ORDER BY id
                """).param("group", groupId).query(Task.class).list());
    }

    @PostMapping(GROUP_SCOPE + "/tasks")
    @Transactional(isolation = Isolation.READ_COMMITTED)
    Result<Task> createTask(@PathVariable long offeringId, @PathVariable long assignmentId, @PathVariable long groupId,
                            @RequestBody TaskInput input) {
        var actor = CurrentUser.require();
        Group group = workspace(offeringId, assignmentId, groupId, true, true);
        if (actor.role() == Role.STUDENT) {
            requireLeader(group, actor.userId());
        }
        requireMember(groupId, input.assigneeUserId());
        String title = checkedTitle(input.title());
        long id = insert(db.sql("""
                INSERT INTO coursework_group_task (group_id, title, assignee_user_id) VALUES (:group, :title, :user)
                """).param("group", groupId).param("title", title).param("user", input.assigneeUserId()));
        return Result.success(new Task(id, title, input.assigneeUserId(), Status.PENDING));
    }

    @PatchMapping(GROUP_SCOPE + "/tasks/{taskId}/assignee")
    @Transactional(isolation = Isolation.READ_COMMITTED)
    Result<Task> assign(@PathVariable long offeringId, @PathVariable long assignmentId, @PathVariable long groupId,
                        @PathVariable long taskId, @RequestBody Assignee input) {
        requireLeader(workspace(offeringId, assignmentId, groupId, false, true), CurrentUser.require().userId());
        requireMember(groupId, input.assigneeUserId());
        var existing = task(groupId, taskId);
        if (existing.assigneeUserId() != input.assigneeUserId()) {
            db.sql("UPDATE coursework_group_task SET assignee_user_id = :user, status = 'PENDING' WHERE id = :id")
                    .param("user", input.assigneeUserId()).param("id", taskId).update();
        }
        return Result.success(task(groupId, taskId));
    }

    @PatchMapping(GROUP_SCOPE + "/tasks/{taskId}/status")
    @Transactional(isolation = Isolation.READ_COMMITTED)
    Result<Task> status(@PathVariable long offeringId, @PathVariable long assignmentId, @PathVariable long groupId,
                        @PathVariable long taskId, @RequestBody TaskStatus input) {
        workspace(offeringId, assignmentId, groupId, false, true);
        requireAssignee(task(groupId, taskId));
        if (input.status() == null) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        db.sql("UPDATE coursework_group_task SET status = :status WHERE id = :id")
                .param("id", taskId).param("status", input.status().name()).update();
        return Result.success(task(groupId, taskId));
    }

    @PutMapping(GROUP_SCOPE + "/leader")
    @Transactional(isolation = Isolation.READ_COMMITTED)
    Result<GroupSummary> leader(@PathVariable long offeringId, @PathVariable long assignmentId, @PathVariable long groupId,
                                 @RequestBody Leader input) {
        requireLeader(workspace(offeringId, assignmentId, groupId, false, true), CurrentUser.require().userId());
        requireMember(groupId, input.newLeaderUserId());
        updateLeader(groupId, input.newLeaderUserId());
        return Result.success(summary(assignmentId, group(assignmentId, groupId)));
    }

    @GetMapping(GROUP_SCOPE + "/artifacts")
    Result<Page<Artifact>> artifacts(@PathVariable long offeringId, @PathVariable long assignmentId, @PathVariable long groupId,
                                    @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "20") int size) {
        workspace(offeringId, assignmentId, groupId, false, false);
        long offset = Page.offset(page, size);
        String filter = " FROM coursework_group_artifact WHERE group_id = :group";
        long total = db.sql("SELECT COUNT(*)" + filter).param("group", groupId).query(Long.class).single();
        var items = db.sql("""
                SELECT id, task_id AS taskId, uploader_user_id AS uploaderUserId, upload_id AS uploadId, created_at_ms AS createdAtMs
                """ + filter + " ORDER BY id DESC LIMIT :size OFFSET :offset").param("group", groupId).param("size", size)
                .param("offset", offset).query(ArtifactRow.class).list().stream().map(this::artifact).toList();
        return Result.success(new Page<>(items, total, page, size));
    }

    @PostMapping(GROUP_SCOPE + "/artifacts")
    @Transactional(isolation = Isolation.READ_COMMITTED)
    Result<Artifact> addArtifact(@PathVariable long offeringId, @PathVariable long assignmentId, @PathVariable long groupId,
                                 @RequestBody ArtifactInput input) {
        workspace(offeringId, assignmentId, groupId, false, true);
        requireAssignee(task(groupId, input.taskId()));
        long user = CurrentUser.require().userId();
        files.bind(user, List.of(input.uploadId()), Set.of(), attachment -> {});
        long now = System.currentTimeMillis();
        long id = insert(db.sql("""
                INSERT INTO coursework_group_artifact (group_id, task_id, uploader_user_id, upload_id, created_at_ms)
                VALUES (:group, :task, :user, :upload, :now)
                """).param("group", groupId).param("task", input.taskId()).param("user", user)
                .param("upload", input.uploadId()).param("now", now));
        return Result.success(artifact(new ArtifactRow(id, input.taskId(), user, input.uploadId(), now)));
    }

    @GetMapping(GROUP_SCOPE + "/submission")
    Result<SubmissionController.Submission> submitted(@PathVariable long offeringId, @PathVariable long assignmentId,
                                                       @PathVariable long groupId) {
        workspace(offeringId, assignmentId, groupId, false, false);
        return Result.success(submissions.findGroup(assignmentId, groupId).map(row -> submissions.view(row, false)).orElse(null));
    }

    @PostMapping(GROUP_SCOPE + "/submission")
    @Transactional(isolation = Isolation.READ_COMMITTED)
    Result<SubmissionController.Submission> submit(@PathVariable long offeringId, @PathVariable long assignmentId,
                                                    @PathVariable long groupId, @RequestBody GroupSubmission input) {
        long user = CurrentUser.require().userId();
        requireLeader(workspace(offeringId, assignmentId, groupId, false, true), user);
        var assignment = assignment(offeringId, assignmentId, true, false);
        var ids = new ArrayList<Long>(input.uploadIds() == null ? List.of() : input.uploadIds());
        var artifactIds = input.artifactIds() == null ? List.<Long>of() : input.artifactIds();
        if (ids.size() + artifactIds.size() > 3 || ids.stream().anyMatch(Objects::isNull)
                || artifactIds.stream().anyMatch(Objects::isNull)) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        Set<Long> shared = new HashSet<>();
        for (long artifact : artifactIds) {
            long upload = db.sql("SELECT upload_id FROM coursework_group_artifact WHERE id = :id AND group_id = :group")
                    .param("id", artifact).param("group", groupId).query(Long.class).optional()
                    .orElseThrow(() -> new BizException(BizCode.RESOURCE_NOT_FOUND));
            if (ids.contains(upload)) {
                throw new BizException(BizCode.INVALID_REQUEST, "附件重复");
            }
            shared.add(upload);
            ids.add(upload);
        }
        return Result.success(submissions.save(user, assignment, groupId, input.clientRequestId(),
                input.description(), ids, shared));
    }

    @Override
    public String contextType() {
        return "GROUP_ARTIFACT";
    }

    @Override
    public void requireAccess(LoginPrincipal actor, long contextId, long uploadId) {
        var target = db.sql("""
                SELECT f.group_id AS groupId, a.offering_id AS offeringId FROM coursework_group_artifact f
                JOIN coursework_group g ON g.id = f.group_id JOIN coursework_assignment a ON a.id = g.assignment_id
                WHERE f.id = :id AND f.upload_id = :upload AND a.published_at_ms IS NOT NULL
                """).param("id", contextId).param("upload", uploadId).query(ArtifactTarget.class).optional()
                .orElseThrow(() -> new BizException(BizCode.FILE_NOT_FOUND));
        requireStudent(actor, target.offeringId());
        requireMember(target.groupId(), actor.userId());
    }

    private Group workspace(long offeringId, long assignmentId, long groupId, boolean teacherAllowed, boolean lock) {
        var actor = CurrentUser.require();
        boolean teacher = teacherAllowed && actor.role() == Role.TEACHER;
        if (teacher) {
            if (lock) {
                access.requireManager(actor, offeringId, true);
            } else {
                access.requireTeacher(actor, offeringId);
            }
        } else {
            requireStudent(actor, offeringId);
        }
        assignment(offeringId, assignmentId, !teacher, lock);
        Group group = group(assignmentId, groupId);
        if (!teacher) {
            requireMember(groupId, actor.userId());
        }
        return group;
    }

    private void teacherWrite(long offeringId, long assignmentId) {
        var actor = CurrentUser.require();
        if (actor.role() != Role.TEACHER) {
            throw new BizException(BizCode.FORBIDDEN);
        }
        access.requireManager(actor, offeringId, true);
        assignment(offeringId, assignmentId, false, true);
    }

    private AssignmentController.Assignment assignment(long offeringId, long assignmentId, boolean published, boolean lock) {
        var assignment = AssignmentController.require(db, offeringId, assignmentId, published, lock);
        if (assignment.type() != AssignmentController.Kind.GROUP) {
            throw new BizException(BizCode.RESOURCE_NOT_FOUND);
        }
        return assignment;
    }

    private void requireStudent(LoginPrincipal actor, long offeringId) {
        if (actor.role() != Role.STUDENT) {
            throw new BizException(BizCode.FORBIDDEN);
        }
        access.requireMember(actor, offeringId);
    }

    private Group group(long assignmentId, long id) {
        return db.sql("SELECT " + GROUP_COLUMNS + " FROM coursework_group WHERE id = :id AND assignment_id = :assignment")
                .param("id", id).param("assignment", assignmentId).query(Group.class).optional()
                .orElseThrow(() -> new BizException(BizCode.RESOURCE_NOT_FOUND));
    }

    private boolean member(long groupId, long user) {
        return db.sql("SELECT 1 FROM coursework_group_member WHERE group_id = :group AND user_id = :user")
                .param("group", groupId).param("user", user).query(Integer.class).optional().isPresent();
    }

    private void requireMember(long groupId, long user) {
        if (!member(groupId, user)) {
            throw new BizException(BizCode.RESOURCE_NOT_FOUND);
        }
    }

    private void updateLeader(long groupId, long user) {
        db.sql("UPDATE coursework_group SET leader_user_id = :user WHERE id = :id")
                .param("id", groupId).param("user", user).update();
    }

    private static void requireLeader(Group group, long user) {
        if (!Objects.equals(group.leaderUserId(), user)) {
            throw new BizException(BizCode.FORBIDDEN, "该操作仅当前组长可执行");
        }
    }

    private static void requireAssignee(Task task) {
        if (task.assigneeUserId() != CurrentUser.require().userId()) {
            throw new BizException(BizCode.FORBIDDEN, "该操作仅任务负责人可执行");
        }
    }

    private Task task(long groupId, long taskId) {
        return db.sql("""
                SELECT id, title, assignee_user_id AS assigneeUserId, status FROM coursework_group_task
                WHERE id = :id AND group_id = :group
                """).param("id", taskId).param("group", groupId).query(Task.class).optional()
                .orElseThrow(() -> new BizException(BizCode.RESOURCE_NOT_FOUND));
    }

    private GroupSummary summary(long assignmentId, Group group) {
        var people = db.sql("""
                SELECT m.user_id AS userId, COALESCE(s.name, u.stid) AS name FROM coursework_group_member m
                JOIN `user` u ON u.id = m.user_id LEFT JOIN student s ON s.user_id = m.user_id
                WHERE m.group_id = :group ORDER BY m.user_id
                """).param("group", group.id()).query(Member.class).list();
        var progress = db.sql("""
                SELECT COUNT(*) AS totalTasks, COUNT(CASE WHEN status = 'COMPLETED' THEN 1 END) AS completedTasks
                FROM coursework_group_task WHERE group_id = :group
                """).param("group", group.id()).query(Progress.class).single();
        String status = submissions.findGroup(assignmentId, group.id()).isPresent() ? "SUBMITTED" : "NOT_SUBMITTED";
        return new GroupSummary(group.id(), group.name(), group.leaderUserId(), people, progress.completedTasks(),
                progress.totalTasks(), status);
    }

    private Artifact artifact(ArtifactRow row) {
        return new Artifact(row.id(), row.taskId(), row.uploaderUserId(), files.attachment(row.uploadId()),
                Instant.ofEpochMilli(row.createdAtMs()));
    }

    private static long insert(JdbcClient.StatementSpec sql) {
        var key = new GeneratedKeyHolder();
        sql.update(key, "id");
        return Objects.requireNonNull(key.getKey()).longValue();
    }

    private static String checkedTitle(String text) {
        if (text == null || text.isBlank() || text.length() > 128) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        return text.strip();
    }

    enum Status { PENDING, COMPLETED }
    record Named(String name) {}
    record Leader(long newLeaderUserId) {}
    record Assignee(long assigneeUserId) {}
    record TaskInput(String title, long assigneeUserId) {}
    record TaskStatus(Status status) {}
    record Task(long id, String title, long assigneeUserId, Status status) {}
    record Group(long id, String name, Long leaderUserId) {}
    record Member(long userId, String name) {}
    record Progress(long totalTasks, long completedTasks) {}
    record GroupSummary(long id, String name, Long leaderUserId, List<Member> members, long completedTasks,
                        long totalTasks, String submissionStatus) {}
    record ArtifactInput(long taskId, long uploadId) {}
    record ArtifactTarget(long groupId, long offeringId) {}
    record ArtifactRow(long id, long taskId, long uploaderUserId, long uploadId, long createdAtMs) {}
    record Artifact(long id, long taskId, long uploaderUserId, BusinessFiles.Attachment attachment, Instant createdAt) {}
    record GroupSubmission(UUID clientRequestId, String description, List<Long> uploadIds, List<Long> artifactIds) {}
}
