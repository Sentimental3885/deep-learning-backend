package com.sentiexception.interaction.controller;

import com.sentiexception.common.result.Page;
import com.sentiexception.common.result.Result;
import com.sentiexception.framework.context.CurrentUser;
import com.sentiexception.interaction.domain.vo.NotificationVO;
import com.sentiexception.interaction.domain.vo.ReadReceiptVO;
import com.sentiexception.interaction.domain.vo.UnreadCountVO;
import com.sentiexception.interaction.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {
    private final NotificationService notifications;

    @GetMapping
    public Result<Page<NotificationVO>> list(@RequestParam(defaultValue = "false") boolean unreadOnly,
                                             @RequestParam(defaultValue = "1") int page,
                                             @RequestParam(defaultValue = "20") int size) {
        return Result.success(notifications.list(CurrentUser.require().userId(), unreadOnly, page, size));
    }

    @GetMapping("/unread-count")
    public Result<UnreadCountVO> unreadCount() {
        return Result.success(new UnreadCountVO(notifications.unreadCount(CurrentUser.require().userId())));
    }

    @PutMapping("/{notificationId}/read")
    public Result<ReadReceiptVO> read(@PathVariable long notificationId) {
        return Result.success(notifications.read(CurrentUser.require().userId(), notificationId));
    }

    @PutMapping("/read-all")
    public Result<UnreadCountVO> readAll() {
        return Result.success(new UnreadCountVO(notifications.readAll(CurrentUser.require().userId())));
    }
}
