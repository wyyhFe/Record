package com.record.modules.reminder.service;

import com.record.modules.reminder.model.dto.ReminderSettingRequest;
import com.record.modules.reminder.model.vo.NotificationVO;
import com.record.modules.reminder.model.vo.ReminderSettingVO;

import java.util.List;

/**
 * 提醒服务接口（提醒中心 v2：提醒计划 → 站内通知 → 通道投递）。
 */
public interface ReminderService {

    /** 推送结果汇总。 */
    record DispatchResult(int success, int failed) {
        public boolean isAllFailed() { return success == 0 && failed > 0; }
        public int total() { return success + failed; }
    }

    /**
     * 查询当前账号的提醒设置（四类计划开关）。
     */
    ReminderSettingVO getSetting(Long accountId);

    /**
     * 保存当前账号的提醒设置。
     */
    ReminderSettingVO saveSetting(Long accountId, ReminderSettingRequest request);

    /**
     * 发送日记提醒。
     */
    DispatchResult dispatchDiaryReminders();

    /**
     * 发送每日记账提醒。
     */
    DispatchResult dispatchDailyLedgerReminders();

    /**
     * 发送记账月报提醒。
     */
    DispatchResult dispatchMonthlyLedgerReminders();

    /**
     * 发送纪念日提醒。
     */
    DispatchResult dispatchMemorialReminders();

    /**
     * 站内通知列表（unreadOnly=true 只看未读；limit 上限 100，默认 20）。
     */
    List<NotificationVO> listNotifications(Long accountId, boolean unreadOnly, int limit);

    /**
     * 未读通知数。
     */
    long countUnread(Long accountId);

    /**
     * 标记单条已读（不存在或不属于当前账号抛 NOT_FOUND）。
     */
    void markRead(Long accountId, Long notificationId);

    /**
     * 全部标记已读，返回受影响行数。
     */
    int markAllRead(Long accountId);
}
