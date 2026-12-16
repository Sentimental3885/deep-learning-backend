package com.sentiexception.interaction.domain.query;

import com.sentiexception.interaction.domain.vo.NotificationTargetVO;
import com.sentiexception.interaction.domain.vo.NotificationVO;
import java.time.Instant;

public record NotificationRow(
        long id,
        String type,
        String title,
        long offeringId,
        Long assignmentId,
        Long submissionId,
        Long questionId,
        long createdAtMs,
        Long readAtMs) {
    public NotificationVO view() {
        var target = new NotificationTargetVO(offeringId, assignmentId, submissionId, questionId);
        return new NotificationVO(id, type, title, readAtMs == null ? null : Instant.ofEpochMilli(readAtMs),
                Instant.ofEpochMilli(createdAtMs), target);
    }
}
