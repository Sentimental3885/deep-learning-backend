package com.sentiexception.assignment.service;

import com.sentiexception.academic.service.OfferingAccessService;
import com.sentiexception.assignment.domain.dto.GroupLeaderDTO;
import com.sentiexception.assignment.domain.dto.GroupNameDTO;
import com.sentiexception.assignment.domain.dto.GroupSubmissionDTO;
import com.sentiexception.assignment.domain.enums.AssignmentType;
import com.sentiexception.assignment.domain.po.GroupCourseworkPO;
import com.sentiexception.assignment.domain.query.AssignmentRow;
import com.sentiexception.assignment.domain.query.CourseworkGroupRow;
import com.sentiexception.assignment.domain.vo.GroupSummaryVO;
import com.sentiexception.assignment.domain.vo.SubmissionVO;
import com.sentiexception.assignment.mapper.GroupCourseworkMapper;
import com.sentiexception.common.auth.Role;
import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.framework.context.CurrentUser;
import com.sentiexception.framework.context.LoginPrincipal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class GroupCourseworkService {
    private final AssignmentService assignments;
    private final GroupCourseworkMapper mapper;
    private final OfferingAccessService access;
    private final SubmissionService submissions;

    public List<GroupSummaryVO> groups(long offeringId, long assignmentId) {
        access.requireTeacher(CurrentUser.require(), offeringId);
        assignment(offeringId, assignmentId, false, false);
        var groups = mapper.findGroups(assignmentId);
        return groups.stream().map(row -> summary(assignmentId, row)).toList();
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public GroupSummaryVO create(long offeringId, long assignmentId, GroupNameDTO input) {
        teacherWrite(offeringId, assignmentId);
        String name = checkedTitle(input.name());
        try {
            var entity = GroupCourseworkPO.builder()
                    .assignmentId(assignmentId)
                    .name(name)
                    .build();
            mapper.insert(entity);
            long id = entity.getId();
            return summary(assignmentId, new CourseworkGroupRow(id, name, null));
        } catch (DuplicateKeyException duplicate) {
            throw new BizException(BizCode.BUSINESS_CONFLICT, "小组名称已存在");
        }
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public GroupSummaryVO addMember(long offeringId, long assignmentId, long groupId, long userId) {
        teacherWrite(offeringId, assignmentId);
        CourseworkGroupRow group = group(assignmentId, groupId);
        if (member(groupId, userId)) {
            return summary(assignmentId, group);
        }
        if (submissions.findGroup(assignmentId, groupId).isPresent()) {
            throw new BizException(BizCode.BUSINESS_CONFLICT, "正式提交后小组成员已锁定");
        }
        boolean enrolled = mapper.findStudent(offeringId, userId).isPresent();
        if (!enrolled) {
            throw new BizException(BizCode.RESOURCE_NOT_FOUND);
        }
        try {
            mapper.insertMember(assignmentId, groupId, userId);
        } catch (DuplicateKeyException duplicate) {
            throw new BizException(BizCode.BUSINESS_CONFLICT, "学生已加入该作业的其他小组");
        }
        if (group.leaderUserId() == null) {
            updateLeader(groupId, userId);
        }
        return summary(assignmentId, group(assignmentId, groupId));
    }

    public GroupSummaryVO mine(long offeringId, long assignmentId) {
        var actor = CurrentUser.require();
        requireStudent(actor, offeringId);
        assignment(offeringId, assignmentId, true, false);
        return mapper.findGroupId(assignmentId, actor)
                .map(id -> summary(assignmentId, group(assignmentId, id))).orElse(null);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public GroupSummaryVO leader(long offeringId, long assignmentId, long groupId, GroupLeaderDTO input) {
        requireLeader(workspace(offeringId, assignmentId, groupId, false, true), CurrentUser.require().userId());
        requireMember(groupId, input.newLeaderUserId());
        updateLeader(groupId, input.newLeaderUserId());
        return summary(assignmentId, group(assignmentId, groupId));
    }

    public SubmissionVO submitted(long offeringId, long assignmentId, long groupId) {
        workspace(offeringId, assignmentId, groupId, false, false);
        return submissions.findGroup(assignmentId, groupId).map(row -> submissions.view(row, false)).orElse(null);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public SubmissionVO submit(long offeringId, long assignmentId, long groupId, GroupSubmissionDTO input) {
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
            long upload = mapper.findUpload(artifact, groupId)
                    .orElseThrow(() -> new BizException(BizCode.RESOURCE_NOT_FOUND));
            if (ids.contains(upload)) {
                throw new BizException(BizCode.INVALID_REQUEST, "附件重复");
            }
            shared.add(upload);
            ids.add(upload);
        }
        return submissions.save(user, assignment, groupId, input.clientRequestId(),
                input.description(), ids, shared);
    }

    CourseworkGroupRow workspace(long offeringId, long assignmentId, long groupId, boolean teacherAllowed, boolean lock) {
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
        CourseworkGroupRow group = group(assignmentId, groupId);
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

    private AssignmentRow assignment(long offeringId, long assignmentId, boolean published, boolean lock) {
        var assignment = assignments.require(offeringId, assignmentId, published, lock);
        if (assignment.type() != AssignmentType.GROUP) {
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

    private CourseworkGroupRow group(long assignmentId, long id) {
        return mapper.findGroup(id, assignmentId)
                .orElseThrow(() -> new BizException(BizCode.RESOURCE_NOT_FOUND));
    }

    private boolean member(long groupId, long user) {
        return mapper.findMember(groupId, user).isPresent();
    }

    void requireMember(long groupId, long user) {
        if (!member(groupId, user)) {
            throw new BizException(BizCode.RESOURCE_NOT_FOUND);
        }
    }

    private void updateLeader(long groupId, long user) {
        mapper.updateLeader(groupId, user);
    }

    static void requireLeader(CourseworkGroupRow group, long user) {
        if (!Objects.equals(group.leaderUserId(), user)) {
            throw new BizException(BizCode.FORBIDDEN, "该操作仅当前组长可执行");
        }
    }

    private GroupSummaryVO summary(long assignmentId, CourseworkGroupRow group) {
        var people = mapper.findMembers(group);
        var progress = mapper.taskProgress(group);
        String status = submissions.findGroup(assignmentId, group.id()).isPresent() ? "SUBMITTED" : "NOT_SUBMITTED";
        return new GroupSummaryVO(group.id(), group.name(), group.leaderUserId(), people, progress.completedTasks(),
                progress.totalTasks(), status);
    }

    static String checkedTitle(String text) {
        if (text == null || text.isBlank() || text.length() > 128) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        return text.strip();
    }
}
