package com.sentiexception.assignment.mapper;

import com.sentiexception.assignment.domain.dto.TaskAssigneeDTO;
import com.sentiexception.assignment.domain.dto.TaskDTO;
import com.sentiexception.assignment.domain.dto.TaskStatusDTO;
import com.sentiexception.assignment.domain.vo.TaskVO;
import com.sentiexception.framework.jdbc.GeneratedIds;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class GroupTaskMapper {
    private final JdbcClient db;

    public List<TaskVO> findTasks(long groupId) {
        return db.sql("""
                SELECT id, title, assignee_user_id AS assigneeUserId, status FROM coursework_group_task
                WHERE group_id = :group ORDER BY id
                """).param("group", groupId).query(TaskVO.class).list();
    }

    public long insertTask(long groupId, String title, TaskDTO input) {
        return GeneratedIds.insert(db.sql("""
                INSERT INTO coursework_group_task (group_id, title, assignee_user_id) VALUES (:group, :title, :user)
                """).param("group", groupId).param("title", title).param("user", input.assigneeUserId()));
    }

    public int assignTask(TaskAssigneeDTO input, long taskId) {
        return db.sql("UPDATE coursework_group_task SET assignee_user_id = :user, status = 'PENDING' WHERE id = :id")
                    .param("user", input.assigneeUserId()).param("id", taskId).update();
    }

    public int updateStatus(long taskId, TaskStatusDTO input) {
        return db.sql("UPDATE coursework_group_task SET status = :status WHERE id = :id")
                .param("id", taskId).param("status", input.status().name()).update();
    }

    public Optional<TaskVO> findTask(long taskId, long groupId) {
        return db.sql("""
                SELECT id, title, assignee_user_id AS assigneeUserId, status FROM coursework_group_task
                WHERE id = :id AND group_id = :group
                """).param("id", taskId).param("group", groupId).query(TaskVO.class).optional();
    }
}
