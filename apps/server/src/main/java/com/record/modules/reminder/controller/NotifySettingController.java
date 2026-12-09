package com.record.modules.reminder.controller;

import com.record.common.context.AccountContext;
import com.record.common.model.ApiResponse;
import com.record.modules.reminder.model.dto.NotifySettingRequest;
import com.record.modules.reminder.model.vo.NotifySettingVO;
import com.record.modules.reminder.service.NotifySettingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 提醒投递设置接口（IM 机器人 webhook）。
 */
@Tag(name = "提醒投递设置")
@RestController
@RequestMapping("/reminders/notify-setting")
public class NotifySettingController {

    private final NotifySettingService notifySettingService;

    public NotifySettingController(NotifySettingService notifySettingService) {
        this.notifySettingService = notifySettingService;
    }

    @Operation(summary = "查询投递设置")
    @GetMapping
    public ApiResponse<NotifySettingVO> get() {
        return ApiResponse.success(notifySettingService.getSetting(AccountContext.getAccountId()));
    }

    @Operation(summary = "保存投递设置")
    @PutMapping
    public ApiResponse<NotifySettingVO> save(@RequestBody NotifySettingRequest request) {
        return ApiResponse.success(notifySettingService.saveSetting(AccountContext.getAccountId(), request));
    }

    @Operation(summary = "发送测试消息")
    @PostMapping("/test")
    public ApiResponse<Boolean> test() {
        return ApiResponse.success(notifySettingService.sendTest(AccountContext.getAccountId()));
    }
}
