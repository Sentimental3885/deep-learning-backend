package com.sentiexception.interaction;

import com.sentiexception.common.result.Page;
import com.sentiexception.common.result.Result;
import com.sentiexception.framework.auth.CurrentUser;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/notifications")
class NotificationController {
    private final Notifications notifications;

    NotificationController(Notifications notifications) {
        this.notifications = notifications;
    }

    @GetMapping
    Result<Page<Notifications.Item>> list(@RequestParam(defaultValue = "false") boolean unreadOnly,
                                          @RequestParam(defaultValue = "1") int page,
                                          @RequestParam(defaultValue = "20") int size) {
        return Result.success(notifications.list(CurrentUser.require().userId(), unreadOnly, page, size));
    }

    @GetMapping("/unread-count")
    Result<UnreadCount> unreadCount() {
        return Result.success(new UnreadCount(notifications.unreadCount(CurrentUser.require().userId())));
    }

    @PutMapping("/{notificationId}/read")
    Result<Notifications.ReadReceipt> read(@PathVariable long notificationId) {
        return Result.success(notifications.read(CurrentUser.require().userId(), notificationId));
    }

    @PutMapping("/read-all")
    Result<UnreadCount> readAll() {
        return Result.success(new UnreadCount(notifications.readAll(CurrentUser.require().userId())));
    }

    record UnreadCount(long unreadCount) {}
}
