package com.sentiexception.assignment.domain.vo;

import com.sentiexception.file.domain.vo.AttachmentVO;
import java.time.Instant;
import java.util.List;

public record SubmissionVO(long id, long assignmentId, long submitterUserId, Long groupId, String description,
                           List<AttachmentVO> attachments, Instant submittedAt, String gradeStatus,
                           GradeDetailsVO grade) {}
