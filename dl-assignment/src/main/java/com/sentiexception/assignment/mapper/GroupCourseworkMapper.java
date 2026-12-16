package com.sentiexception.assignment.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.sentiexception.assignment.domain.po.GroupCourseworkPO;
import com.sentiexception.assignment.domain.query.ArtifactTarget;
import com.sentiexception.assignment.domain.query.CourseworkGroupRow;
import com.sentiexception.assignment.domain.query.TaskProgressRow;
import com.sentiexception.assignment.domain.vo.MemberVO;
import com.sentiexception.framework.context.LoginPrincipal;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface GroupCourseworkMapper extends BaseMapper<GroupCourseworkPO> {

    List<CourseworkGroupRow> findGroups(@Param("assignmentId") long assignmentId);

    Optional<Integer> findStudent(@Param("offeringId") long offeringId, @Param("userId") long userId);

    int insertMember(
            @Param("assignmentId") long assignmentId,
            @Param("groupId") long groupId,
            @Param("userId") long userId);

    Optional<Long> findGroupId(@Param("assignmentId") long assignmentId, @Param("actor") LoginPrincipal actor);

    Optional<Long> findUpload(@Param("artifact") long artifact, @Param("groupId") long groupId);

    Optional<ArtifactTarget> findDownloadTarget(
            @Param("contextId") long contextId,
            @Param("uploadId") long uploadId);

    Optional<CourseworkGroupRow> findGroup(@Param("id") long id, @Param("assignmentId") long assignmentId);

    Optional<Integer> findMember(@Param("groupId") long groupId, @Param("user") long user);

    int updateLeader(@Param("groupId") long groupId, @Param("user") long user);

    List<MemberVO> findMembers(@Param("group") CourseworkGroupRow group);

    TaskProgressRow taskProgress(@Param("group") CourseworkGroupRow group);
}
