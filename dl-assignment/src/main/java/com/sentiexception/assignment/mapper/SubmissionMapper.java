package com.sentiexception.assignment.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.sentiexception.assignment.domain.po.SubmissionPO;
import com.sentiexception.assignment.domain.query.DownloadTarget;
import com.sentiexception.assignment.domain.query.SubmissionRow;
import com.sentiexception.framework.context.LoginPrincipal;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface SubmissionMapper extends BaseMapper<SubmissionPO> {

    int insertAttachment(@Param("id") long id, @Param("uploadId") long uploadId, @Param("position") int position);

    Optional<DownloadTarget> findDownloadTarget(
            @Param("contextId") long contextId,
            @Param("uploadId") long uploadId);

    Optional<Integer> findMember(@Param("target") DownloadTarget target, @Param("actor") LoginPrincipal actor);

    Optional<SubmissionRow> findMine(@Param("assignmentId") long assignmentId, @Param("userId") long userId);

    Optional<SubmissionRow> findGroup(@Param("assignmentId") long assignmentId, @Param("groupId") long groupId);

    Optional<SubmissionRow> findSubmission(
            @Param("assignmentId") long assignmentId,
            @Param("submissionId") long submissionId);

    List<Long> attachmentIds(@Param("id") long id);

    Long countSubmissions(@Param("assignmentId") long assignmentId);

    List<SubmissionRow> findSubmissions(
            @Param("assignmentId") long assignmentId,
            @Param("size") int size,
            @Param("offset") long offset);
}
