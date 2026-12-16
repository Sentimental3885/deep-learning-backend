package com.sentiexception.assignment.mapper;

import com.sentiexception.assignment.domain.po.CourseworkGroupPO;
import com.sentiexception.assignment.domain.query.ArtifactTarget;
import com.sentiexception.assignment.domain.query.TaskProgressRow;
import com.sentiexception.assignment.domain.vo.MemberVO;
import com.sentiexception.framework.auth.LoginPrincipal;
import com.sentiexception.framework.jdbc.GeneratedIds;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class GroupCourseworkMapper {
    private static final String GROUP_COLUMNS = "id, name, leader_user_id AS leaderUserId";

    private final JdbcClient db;

    public List<CourseworkGroupPO> findGroups(long assignmentId) {
        return db.sql("SELECT " + GROUP_COLUMNS + " FROM coursework_group WHERE assignment_id = :id ORDER BY id")
                .param("id", assignmentId).query(CourseworkGroupPO.class).list();
    }

    public long insertGroup(long assignmentId, String name) {
        return GeneratedIds.insert(db.sql("INSERT INTO coursework_group (assignment_id, name) VALUES (:id, :name)")
                    .param("id", assignmentId).param("name", name));
    }

    public Optional<Integer> findStudent(long offeringId, long userId) {
        return db.sql("""
                SELECT 1 FROM academic_enrollment e JOIN `user` u ON u.id = e.user_id
                WHERE e.offering_id = :offering AND e.user_id = :user AND u.role = 3 AND u.status = 0
                """).param("offering", offeringId).param("user", userId).query(Integer.class).optional();
    }

    public int insertMember(long assignmentId, long groupId, long userId) {
        return db.sql("""
                    INSERT INTO coursework_group_member (assignment_id, group_id, user_id) VALUES (:assignment, :group, :user)
                    """).param("assignment", assignmentId).param("group", groupId).param("user", userId).update();
    }

    public Optional<Long> findGroupId(long assignmentId, LoginPrincipal actor) {
        return db.sql("""
                SELECT group_id FROM coursework_group_member WHERE assignment_id = :id AND user_id = :user
                """).param("id", assignmentId).param("user", actor.userId()).query(Long.class).optional();
    }

    public Optional<Long> findUpload(long artifact, long groupId) {
        return db.sql("SELECT upload_id FROM coursework_group_artifact WHERE id = :id AND group_id = :group")
                    .param("id", artifact).param("group", groupId).query(Long.class).optional();
    }

    public Optional<ArtifactTarget> findDownloadTarget(long contextId, long uploadId) {
        return db.sql("""
                SELECT f.group_id AS groupId, a.offering_id AS offeringId FROM coursework_group_artifact f
                JOIN coursework_group g ON g.id = f.group_id JOIN coursework_assignment a ON a.id = g.assignment_id
                WHERE f.id = :id AND f.upload_id = :upload AND a.published_at_ms IS NOT NULL
                """).param("id", contextId).param("upload", uploadId).query(ArtifactTarget.class).optional();
    }

    public Optional<CourseworkGroupPO> findGroup(long id, long assignmentId) {
        return db.sql("SELECT " + GROUP_COLUMNS + " FROM coursework_group WHERE id = :id AND assignment_id = :assignment")
                .param("id", id).param("assignment", assignmentId).query(CourseworkGroupPO.class).optional();
    }

    public Optional<Integer> findMember(long groupId, long user) {
        return db.sql("SELECT 1 FROM coursework_group_member WHERE group_id = :group AND user_id = :user")
                .param("group", groupId).param("user", user).query(Integer.class).optional();
    }

    public int updateLeader(long groupId, long user) {
        return db.sql("UPDATE coursework_group SET leader_user_id = :user WHERE id = :id")
                .param("id", groupId).param("user", user).update();
    }

    public List<MemberVO> findMembers(CourseworkGroupPO group) {
        return db.sql("""
                SELECT m.user_id AS userId, COALESCE(s.name, u.stid) AS name FROM coursework_group_member m
                JOIN `user` u ON u.id = m.user_id LEFT JOIN student s ON s.user_id = m.user_id
                WHERE m.group_id = :group ORDER BY m.user_id
                """).param("group", group.id()).query(MemberVO.class).list();
    }

    public TaskProgressRow taskProgress(CourseworkGroupPO group) {
        return db.sql("""
                SELECT COUNT(*) AS totalTasks, COUNT(CASE WHEN status = 'COMPLETED' THEN 1 END) AS completedTasks
                FROM coursework_group_task WHERE group_id = :group
                """).param("group", group.id()).query(TaskProgressRow.class).single();
    }
}
