package com.sentiexception.assignment.service;

import com.sentiexception.assignment.domain.dto.TaskAssigneeDTO;
import com.sentiexception.assignment.domain.dto.TaskDTO;
import com.sentiexception.assignment.domain.dto.TaskStatusDTO;
import com.sentiexception.assignment.domain.enums.GroupTaskStatus;
import com.sentiexception.assignment.domain.po.GroupTaskPO;
import com.sentiexception.assignment.domain.query.CourseworkGroupRow;
import com.sentiexception.assignment.domain.vo.TaskVO;
import com.sentiexception.assignment.mapper.GroupTaskMapper;
import com.sentiexception.common.auth.Role;
import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.framework.context.CurrentUser;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class GroupTaskService {
    private final GroupTaskMapper mapper;
    private final GroupCourseworkService groups;

    public List<TaskVO> tasks(long offeringId, long assignmentId, long groupId) {
        groups.workspace(offeringId, assignmentId, groupId, true, false);
        return mapper.findTasks(groupId);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public TaskVO createTask(long offeringId, long assignmentId, long groupId, TaskDTO input) {
        var actor = CurrentUser.require();
        CourseworkGroupRow group = groups.workspace(offeringId, assignmentId, groupId, true, true);
        if (actor.role() == Role.STUDENT) {
            GroupCourseworkService.requireLeader(group, actor.userId());
        }
        groups.requireMember(groupId, input.assigneeUserId());
        String title = GroupCourseworkService.checkedTitle(input.title());
        var entity = GroupTaskPO.builder()
                .groupId(groupId)
                .title(title)
                .assigneeUserId(input.assigneeUserId())
                .build();
        mapper.insert(entity);
        long id = entity.getId();
        return new TaskVO(id, title, input.assigneeUserId(), GroupTaskStatus.PENDING);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public TaskVO assign(long offeringId, long assignmentId, long groupId, long taskId, TaskAssigneeDTO input) {
        GroupCourseworkService.requireLeader(groups.workspace(offeringId, assignmentId, groupId, false, true), CurrentUser.require().userId());
        groups.requireMember(groupId, input.assigneeUserId());
        var existing = task(groupId, taskId);
        if (existing.assigneeUserId() != input.assigneeUserId()) {
            mapper.assignTask(input, taskId);
        }
        return task(groupId, taskId);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public TaskVO status(long offeringId, long assignmentId, long groupId, long taskId, TaskStatusDTO input) {
        groups.workspace(offeringId, assignmentId, groupId, false, true);
        requireAssignee(task(groupId, taskId));
        if (input.status() == null) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        mapper.updateStatus(taskId, input);
        return task(groupId, taskId);
    }

    static void requireAssignee(TaskVO task) {
        if (task.assigneeUserId() != CurrentUser.require().userId()) {
            throw new BizException(BizCode.FORBIDDEN, "该操作仅任务负责人可执行");
        }
    }

    TaskVO task(long groupId, long taskId) {
        return mapper.findTask(taskId, groupId)
                .orElseThrow(() -> new BizException(BizCode.RESOURCE_NOT_FOUND));
    }
}
