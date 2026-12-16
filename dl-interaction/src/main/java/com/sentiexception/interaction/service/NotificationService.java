package com.sentiexception.interaction.service;

import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.common.result.Page;
import com.sentiexception.interaction.domain.query.NotificationRow;
import com.sentiexception.interaction.domain.vo.NotificationVO;
import com.sentiexception.interaction.domain.vo.ReadReceiptVO;
import com.sentiexception.interaction.mapper.NotificationMapper;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class NotificationService {
    private final NotificationMapper mapper;

    @Transactional(propagation = Propagation.MANDATORY)
    public void questionReplied(long userId, long offeringId, long questionId, String title, long now) {
        mapper.insertReplyNotification(userId, "课程答疑已回复：" + title, offeringId, questionId, now);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void gradePublished(long userId, long offeringId, long assignmentId, long submissionId,
                               String assignmentTitle, long now) {
        mapper.insertGradeNotification(userId, "作业反馈已发布：" + assignmentTitle, offeringId, assignmentId, submissionId, now);
    }

    public Page<NotificationVO> list(long userId, boolean unreadOnly, int page, int size) {
        long offset = Page.offset(page, size);
        long count = mapper.countNotifications(userId, unreadOnly);
        var items = mapper.findNotifications(userId, unreadOnly, size, offset).stream().map(NotificationRow::view).toList();
        return new Page<>(items, count, page, size);
    }

    public long unreadCount(long userId) {
        return mapper.unreadCount(userId);
    }

    public ReadReceiptVO read(long userId, long notificationId) {
        mapper.markRead(userId, notificationId, System.currentTimeMillis());
        long readAt = mapper.findReadTime(notificationId, userId)
                .orElseThrow(() -> new BizException(BizCode.RESOURCE_NOT_FOUND));
        return new ReadReceiptVO(notificationId, Instant.ofEpochMilli(readAt));
    }

    public long readAll(long userId) {
        mapper.markAllRead(userId, System.currentTimeMillis());
        return unreadCount(userId);
    }
}
