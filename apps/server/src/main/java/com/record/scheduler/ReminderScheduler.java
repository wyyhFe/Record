package com.record.scheduler;

import com.record.modules.reminder.service.ReminderService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/**
 * 提醒任务调度器。
 * `@Scheduled` 表示方法会按照指定的 cron 表达式自动执行。
 */
@Component
public class ReminderScheduler {

    private final ReminderService reminderService;

    public ReminderScheduler(ReminderService reminderService) {
        this.reminderService = reminderService;
    }

    /**
     * 每天晚上 22:00 执行一次日记提醒检查。
     * 只有当天还没有写日记的用户才会收到提醒。
     * `0 0 22 * * ?` 表示每天 22:00:00 执行一次。
     */
    @Scheduled(cron = "0 0 22 * * ?")
    public void diaryReminder() {
        reminderService.dispatchDiaryReminders();
    }

    /**
     * 每天早上 08:05 检查纪念日提醒。
     * `0 5 8 * * ?` 表示每天 08:05:00 执行一次。
     */
    @Scheduled(cron = "0 5 8 * * ?")
    public void memorialReminder() {
        reminderService.dispatchMemorialReminders();
    }
}
