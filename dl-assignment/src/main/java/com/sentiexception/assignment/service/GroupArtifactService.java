package com.sentiexception.assignment.service;

import com.sentiexception.assignment.domain.dto.ArtifactDTO;
import com.sentiexception.assignment.domain.po.GroupArtifactPO;
import com.sentiexception.assignment.domain.query.ArtifactRow;
import com.sentiexception.assignment.domain.vo.ArtifactVO;
import com.sentiexception.assignment.mapper.GroupArtifactMapper;
import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.common.result.Page;
import com.sentiexception.file.service.BusinessFileService;
import com.sentiexception.framework.context.CurrentUser;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class GroupArtifactService {
    private final GroupArtifactMapper mapper;
    private final GroupCourseworkService groups;
    private final GroupTaskService tasks;
    private final BusinessFileService files;

    public Page<ArtifactVO> artifacts(long offeringId, long assignmentId, long groupId, int page, int size) {
        groups.workspace(offeringId, assignmentId, groupId, false, false);
        long offset = Page.offset(page, size);
        long total = mapper.countArtifacts(groupId);
        var items = mapper.findArtifacts(groupId, size, offset).stream().map(this::artifact).toList();
        return new Page<>(items, total, page, size);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ArtifactVO addArtifact(long offeringId, long assignmentId, long groupId, ArtifactDTO input) {
        groups.workspace(offeringId, assignmentId, groupId, false, true);
        GroupTaskService.requireAssignee(tasks.task(groupId, input.taskId()));
        long user = CurrentUser.require().userId();
        files.bind(user, List.of(input.uploadId()), Set.of(), attachment -> {});
        long now = System.currentTimeMillis();
        var entity = GroupArtifactPO.builder()
                .groupId(groupId)
                .taskId(input.taskId())
                .uploaderUserId(user)
                .uploadId(input.uploadId())
                .createdAtMs(now)
                .build();
        mapper.insert(entity);
        long id = entity.getId();
        return artifact(new ArtifactRow(id, input.taskId(), user, input.uploadId(), now));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void removeArtifact(long offeringId, long assignmentId, long groupId, long artifactId) {
        var group = groups.workspace(offeringId, assignmentId, groupId, false, true);
        var artifact = mapper.selectById(artifactId);
        if (artifact == null || artifact.getGroupId() != groupId) {
            throw new BizException(BizCode.RESOURCE_NOT_FOUND);
        }
        long user = CurrentUser.require().userId();
        if (artifact.getUploaderUserId() != user) {
            GroupCourseworkService.requireLeader(group, user);
        }
        if (mapper.isSubmitted(artifact.getUploadId())) {
            throw new BizException(BizCode.BUSINESS_CONFLICT, "该成果已被正式提交引用，无法移除");
        }
        mapper.deleteById(artifactId);
        files.release(artifact.getUploadId());
    }

    private ArtifactVO artifact(ArtifactRow row) {
        return new ArtifactVO(row.id(), row.taskId(), row.uploaderUserId(), files.attachment(row.uploadId()),
                Instant.ofEpochMilli(row.createdAtMs()));
    }
}
