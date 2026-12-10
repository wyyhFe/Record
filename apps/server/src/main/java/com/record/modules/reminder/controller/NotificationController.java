package com.record.modules.reminder.controller;

import com.record.common.context.AccountContext;
import com.record.common.model.ApiResponse;
import com.record.modules.reminder.model.vo.NotificationVO;
import com.record.modules.reminder.service.NotificationStreamService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

/**
 * 站内通知接口（H5 消息中心）。
 */
@Tag(name = "站内通知")
@RestController
@RequestMapping("/notifications")
public class NotificationController {

    private final com.record.modules.reminder.service.ReminderService reminderService;
    private final NotificationStreamService notificationStreamService;

    public NotificationController(com.record.modules.reminder.service.ReminderService reminderService,
                                  NotificationStreamService notificationStreamService) {
        this.reminderService = reminderService;
        this.notificationStreamService = notificationStreamService;
    }

    /**
     * SSE 长连接：新通知落库时由 NotificationStreamService 推给该账号的所有在线标签页。
     *
     * <p>鉴权走 {@code ?token=}：浏览器 EventSource 无法自定义请求头，JwtAuthenticationFilter
     * 对该路径额外接受查询参数里的 accessToken。返回体是流，不套 ApiResponse。</p>
     */
    @Operation(summary = "站内通知推送（SSE 长连接，token 放查询参数）")
    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream() {
        return notificationStreamService.subscribe(AccountContext.getAccountId());
    }

    @Operation(summary = "通知列表（unreadOnly=true 只看未读，limit 默认 20 上限 100）")
    @GetMapping
    public ApiResponse<List<NotificationVO>> list(
            @RequestParam(defaultValue = "false") boolean unreadOnly,
            @RequestParam(defaultValue = "20") int limit) {
        return ApiResponse.success(reminderService.listNotifications(AccountContext.getAccountId(), unreadOnly, limit));
    }

    @Operation(summary = "未读通知数")
    @GetMapping("/unread-count")
    public ApiResponse<Long> unreadCount() {
        return ApiResponse.success(reminderService.countUnread(AccountContext.getAccountId()));
    }

    @Operation(summary = "标记单条已读")
    @PutMapping("/{id}/read")
    public ApiResponse<Void> markRead(@PathVariable Long id) {
        reminderService.markRead(AccountContext.getAccountId(), id);
        return ApiResponse.success();
    }

    @Operation(summary = "全部标记已读")
    @PutMapping("/read-all")
    public ApiResponse<Integer> markAllRead() {
        return ApiResponse.success(reminderService.markAllRead(AccountContext.getAccountId()));
    }
}
