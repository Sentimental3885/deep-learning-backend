package com.sentiexception.assignment.domain.vo;

import com.sentiexception.file.domain.vo.AttachmentVO;
import java.time.Instant;

public record ArtifactVO(long id, long taskId, long uploaderUserId, AttachmentVO attachment, Instant createdAt) {}
