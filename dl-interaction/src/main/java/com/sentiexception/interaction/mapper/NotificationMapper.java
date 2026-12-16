package com.sentiexception.interaction.mapper;

import com.sentiexception.interaction.domain.query.NotificationRow;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface NotificationMapper {

    int insertReplyNotification(
            @Param("userId") long userId,
            @Param("title") String title,
            @Param("offeringId") long offeringId,
            @Param("questionId") long questionId,
            @Param("now") long now);

    int insertGradeNotification(
            @Param("userId") long userId,
            @Param("assignmentTitle") String assignmentTitle,
            @Param("offeringId") long offeringId,
            @Param("assignmentId") long assignmentId,
            @Param("submissionId") long submissionId,
            @Param("now") long now);

    Long unreadCount(@Param("userId") long userId);

    int markRead(
            @Param("userId") long userId, @Param("notificationId") long notificationId,
            @Param("now") long now);

    Optional<Long> findReadTime(@Param("notificationId") long notificationId, @Param("userId") long userId);

    int markAllRead(
            @Param("userId") long userId,
            @Param("now") long now);

    Long countNotifications(@Param("userId") long userId, @Param("unreadOnly") boolean unreadOnly);

    List<NotificationRow> findNotifications(
            @Param("userId") long userId,
            @Param("unreadOnly") boolean unreadOnly,
            @Param("size") int size,
            @Param("offset") long offset);
}
