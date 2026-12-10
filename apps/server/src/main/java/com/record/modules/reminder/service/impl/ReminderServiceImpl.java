package com.record.modules.reminder.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.record.common.enums.DeliveryStatus;
import com.record.common.enums.LedgerType;
import com.record.common.enums.NotificationChannel;
import com.record.common.enums.ReminderBusinessType;
import com.record.common.enums.WebhookType;
import com.record.common.exception.BusinessException;
import com.record.common.exception.ErrorCode;
import com.record.integration.notify.WebhookNotifyEvent;
import com.record.modules.diary.mapper.DiaryMapper;
import com.record.modules.diary.model.entity.Diary;
import com.record.modules.ledger.mapper.LedgerBookMapper;
import com.record.modules.ledger.mapper.LedgerEntryMapper;
import com.record.modules.ledger.model.entity.LedgerBook;
import com.record.modules.ledger.model.entity.LedgerEntry;
import com.record.modules.memorial.mapper.MemorialDayMapper;
import com.record.modules.memorial.model.entity.MemorialDay;
import com.record.modules.reminder.mapper.NotificationDeliveryMapper;
import com.record.modules.reminder.mapper.NotificationMapper;
import com.record.modules.reminder.mapper.ReminderPlanMapper;
import com.record.modules.reminder.mapper.UserNotifySettingMapper;
import com.record.modules.reminder.model.dto.ReminderSettingRequest;
import com.record.modules.reminder.model.entity.Notification;
import com.record.modules.reminder.model.entity.NotificationDelivery;
import com.record.modules.reminder.model.entity.ReminderPlan;
import com.record.modules.reminder.model.entity.UserNotifySetting;
import com.record.modules.reminder.model.vo.NotificationVO;
import com.record.modules.reminder.model.vo.ReminderSettingVO;
import com.record.modules.reminder.service.NotificationStreamService;
import com.record.modules.reminder.service.ReminderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 提醒服务实现（提醒中心 v2）。
 *
 * <p>微信订阅消息/公众号模板消息通道已随 D6 下线；新模型 = 提醒计划（biz_reminder_plan）
 * → 站内通知（biz_notification，H5 消息中心直接消费）→ 通道投递（biz_notification_delivery，
 * 一期只投 INBOX，后续可扩 EMAIL/APP_PUSH）。</p>
 *
 * <p>四类提醒的固定时点由 ReminderScheduler 调度：
 * 日记 22:00 / 记账日报 20:30 / 记账月报 每月末 21:00 / 纪念日 08:05。
 * 本实现幂等：同一 账号×业务类型×业务日期×目标 的通知只会创建一次。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReminderServiceImpl implements ReminderService {

    /** 通知列表单页上限。 */
    private static final int MAX_LIST_LIMIT = 100;
    private static final int DEFAULT_LIST_LIMIT = 20;

    private final ReminderPlanMapper reminderPlanMapper;
    private final NotificationMapper notificationMapper;
    private final NotificationDeliveryMapper notificationDeliveryMapper;
    private final UserNotifySettingMapper userNotifySettingMapper;
    private final DiaryMapper diaryMapper;
    private final LedgerEntryMapper ledgerEntryMapper;
    private final LedgerBookMapper ledgerBookMapper;
    private final MemorialDayMapper memorialDayMapper;
    private final ApplicationEventPublisher eventPublisher;
    private final NotificationStreamService notificationStreamService;

    // ==================== 设置 ====================

    @Override
    public ReminderSettingVO getSetting(Long accountId) {
        List<ReminderPlan> plans = reminderPlanMapper.selectList(new LambdaQueryWrapper<ReminderPlan>()
                .eq(ReminderPlan::getAccountId, accountId)
                .eq(ReminderPlan::getTargetId, 0L));
        return ReminderSettingVO.builder()
                .diaryReminderEnabled(findEnabled(plans, ReminderBusinessType.DIARY_DAILY))
                .ledgerDailyReminderEnabled(findEnabled(plans, ReminderBusinessType.LEDGER_DAILY))
                .ledgerMonthlyReminderEnabled(findEnabled(plans, ReminderBusinessType.LEDGER_MONTHLY))
                .memorialReminderEnabled(findEnabled(plans, ReminderBusinessType.MEMORIAL_DAY))
                .build();
    }

    private boolean findEnabled(List<ReminderPlan> plans, ReminderBusinessType type) {
        return plans.stream()
                .filter(plan -> plan.getBusinessType() == type)
                .map(ReminderPlan::getEnabled)
                .findFirst()
                .orElse(false);
    }

    @Override
    @Transactional
    public ReminderSettingVO saveSetting(Long accountId, ReminderSettingRequest request) {
        upsertPlan(accountId, ReminderBusinessType.DIARY_DAILY, request.getDiaryReminderEnabled());
        upsertPlan(accountId, ReminderBusinessType.LEDGER_DAILY, request.getLedgerDailyReminderEnabled());
        upsertPlan(accountId, ReminderBusinessType.LEDGER_MONTHLY, request.getLedgerMonthlyReminderEnabled());
        upsertPlan(accountId, ReminderBusinessType.MEMORIAL_DAY, request.getMemorialReminderEnabled());
        return getSetting(accountId);
    }

    private void upsertPlan(Long accountId, ReminderBusinessType type, Boolean enabled) {
        boolean on = Boolean.TRUE.equals(enabled);
        ReminderPlan existing = reminderPlanMapper.selectOne(new LambdaQueryWrapper<ReminderPlan>()
                .eq(ReminderPlan::getAccountId, accountId)
                .eq(ReminderPlan::getBusinessType, type)
                .eq(ReminderPlan::getTargetId, 0L)
                .last("LIMIT 1"));
        if (existing != null) {
            existing.setEnabled(on);
            reminderPlanMapper.updateById(existing);
            return;
        }
        ReminderPlan plan = new ReminderPlan();
        plan.setAccountId(accountId);
        plan.setBusinessType(type);
        plan.setTargetId(0L);
        plan.setEnabled(on);
        reminderPlanMapper.insert(plan);
    }

    // ==================== 四类调度（ReminderScheduler 按固定时点调用） ====================

    @Override
    public DispatchResult dispatchDiaryReminders() {
        LocalDate today = LocalDate.now();
        int success = 0;
        int failed = 0;
        List<ReminderPlan> plans = listEnabledPlans(ReminderBusinessType.DIARY_DAILY);
        log.info("[dispatchDiaryReminders] plans={}", plans.size());
        for (ReminderPlan plan : plans) {
            try {
                if (hasSent(plan.getAccountId(), ReminderBusinessType.DIARY_DAILY, today, 0L)) {
                    continue;
                }
                boolean hasDiaryToday = diaryMapper.selectCount(new LambdaQueryWrapper<Diary>()
                        .eq(Diary::getAccountId, plan.getAccountId())
                        .eq(Diary::getRecordDate, today)
                        .isNull(Diary::getDeletedAt)) > 0;
                if (!hasDiaryToday) {
                    createInboxNotification(plan.getAccountId(), ReminderBusinessType.DIARY_DAILY,
                            today, 0L, "今日日记还未记录", "一天即将结束，写一篇日记记录今天吧");
                }
                success++;
            } catch (Exception ex) {
                log.error("[dispatchDiaryReminders] account={} 推送失败", plan.getAccountId(), ex);
                failed++;
            }
        }
        return new DispatchResult(success, failed);
    }

    @Override
    public DispatchResult dispatchDailyLedgerReminders() {
        LocalDate today = LocalDate.now();
        int success = 0;
        int failed = 0;
        List<ReminderPlan> plans = listEnabledPlans(ReminderBusinessType.LEDGER_DAILY);
        log.info("[dispatchDailyLedgerReminders] plans={}", plans.size());
        for (ReminderPlan plan : plans) {
            try {
                if (hasSent(plan.getAccountId(), ReminderBusinessType.LEDGER_DAILY, today, 0L)) {
                    continue;
                }
                boolean hasEntryToday = ledgerEntryMapper.selectCount(new LambdaQueryWrapper<LedgerEntry>()
                        .eq(LedgerEntry::getAccountId, plan.getAccountId())
                        .eq(LedgerEntry::getEntryDate, today)
                        .isNull(LedgerEntry::getDeletedAt)) > 0;
                if (!hasEntryToday) {
                    createInboxNotification(plan.getAccountId(), ReminderBusinessType.LEDGER_DAILY,
                            today, 0L, "今日账单还未记录", "今天还没有记账，快去记一笔吧");
                }
                success++;
            } catch (Exception ex) {
                log.error("[dispatchDailyLedgerReminders] account={} 推送失败", plan.getAccountId(), ex);
                failed++;
            }
        }
        return new DispatchResult(success, failed);
    }

    @Override
    public DispatchResult dispatchMonthlyLedgerReminders() {
        LocalDate today = LocalDate.now();
        YearMonth month = YearMonth.now();
        int success = 0;
        int failed = 0;
        List<ReminderPlan> plans = listEnabledPlans(ReminderBusinessType.LEDGER_MONTHLY);
        log.info("[dispatchMonthlyLedgerReminders] plans={}", plans.size());
        for (ReminderPlan plan : plans) {
            try {
                List<LedgerBook> books = ledgerBookMapper.selectList(new LambdaQueryWrapper<LedgerBook>()
                        .eq(LedgerBook::getAccountId, plan.getAccountId()));
                for (LedgerBook book : books) {
                    if (hasSent(plan.getAccountId(), ReminderBusinessType.LEDGER_MONTHLY, today, book.getId())) {
                        continue;
                    }
                    LedgerMonthlySummary summary = calculateMonthlyLedgerSummary(
                            plan.getAccountId(), book.getId(), month);
                    String title = book.getName() + " 月报";
                    String content = month.format(DateTimeFormatter.ofPattern("yyyy-MM"))
                            + " 收入 " + summary.income().toPlainString()
                            + " 元，支出 " + summary.expense().toPlainString()
                            + " 元，进入账本查看详情";
                    createInboxNotification(plan.getAccountId(), ReminderBusinessType.LEDGER_MONTHLY,
                            today, book.getId(), title, content);
                }
                success++;
            } catch (Exception ex) {
                log.error("[dispatchMonthlyLedgerReminders] account={} 推送失败", plan.getAccountId(), ex);
                failed++;
            }
        }
        return new DispatchResult(success, failed);
    }

    @Override
    public DispatchResult dispatchMemorialReminders() {
        LocalDate today = LocalDate.now();
        int success = 0;
        int failed = 0;
        List<ReminderPlan> plans = listEnabledPlans(ReminderBusinessType.MEMORIAL_DAY);
        log.info("[dispatchMemorialReminders] plans={}", plans.size());
        for (ReminderPlan plan : plans) {
            try {
                List<MemorialDay> memorialDays = memorialDayMapper.selectList(new LambdaQueryWrapper<MemorialDay>()
                        .eq(MemorialDay::getAccountId, plan.getAccountId())
                        .eq(MemorialDay::getStatus, com.record.common.enums.CommonStatus.ENABLED));
                for (MemorialDay memorialDay : memorialDays) {
                    if (!matchesToday(memorialDay, today)) {
                        continue;
                    }
                    if (hasSent(plan.getAccountId(), ReminderBusinessType.MEMORIAL_DAY, today, memorialDay.getId())) {
                        continue;
                    }
                    createInboxNotification(plan.getAccountId(), ReminderBusinessType.MEMORIAL_DAY,
                            today, memorialDay.getId(),
                            "纪念日提醒：" + memorialDay.getTitle(),
                            "今天是「" + memorialDay.getTitle() + "」，去看看属于它的回忆吧");
                }
                success++;
            } catch (Exception ex) {
                log.error("[dispatchMemorialReminders] account={} 推送失败", plan.getAccountId(), ex);
                failed++;
            }
        }
        return new DispatchResult(success, failed);
    }

    /** 纪念日是否命中今天：每年重复比月日，否则比完整日期。 */
    private boolean matchesToday(MemorialDay memorialDay, LocalDate today) {
        if (Boolean.TRUE.equals(memorialDay.getAnnualRepeat())) {
            return memorialDay.getMemorialDate().getMonth() == today.getMonth()
                    && memorialDay.getMemorialDate().getDayOfMonth() == today.getDayOfMonth();
        }
        return memorialDay.getMemorialDate().isEqual(today);
    }

    // ==================== 站内通知查询 ====================

    @Override
    public List<NotificationVO> listNotifications(Long accountId, boolean unreadOnly, int limit) {
        int safeLimit = limit <= 0 ? DEFAULT_LIST_LIMIT : Math.min(limit, MAX_LIST_LIMIT);
        List<Notification> notifications = notificationMapper.selectList(new LambdaQueryWrapper<Notification>()
                .eq(Notification::getAccountId, accountId)
                .eq(unreadOnly, Notification::getReadFlag, false)
                .orderByDesc(Notification::getCreatedAt)
                .last("LIMIT " + safeLimit));
        return notifications.stream().map(this::toVO).toList();
    }

    @Override
    public long countUnread(Long accountId) {
        return notificationMapper.selectCount(new LambdaQueryWrapper<Notification>()
                .eq(Notification::getAccountId, accountId)
                .eq(Notification::getReadFlag, false));
    }

    @Override
    public void markRead(Long accountId, Long notificationId) {
        Notification notification = notificationMapper.selectById(notificationId);
        if (notification == null || !notification.getAccountId().equals(accountId)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "通知不存在");
        }
        notification.setReadFlag(true);
        notificationMapper.updateById(notification);
    }

    @Override
    public int markAllRead(Long accountId) {
        Notification updated = new Notification();
        updated.setReadFlag(true);
        return notificationMapper.update(updated, new LambdaUpdateWrapper<Notification>()
                .eq(Notification::getAccountId, accountId)
                .eq(Notification::getReadFlag, false));
    }

    private NotificationVO toVO(Notification notification) {
        return NotificationVO.builder()
                .id(notification.getId())
                .businessType(notification.getBusinessType() == null ? null : notification.getBusinessType().getCode())
                .businessDate(notification.getBusinessDate())
                .targetId(notification.getTargetId())
                .title(notification.getTitle())
                .content(notification.getContent())
                .readFlag(notification.getReadFlag())
                .createdAt(notification.getCreatedAt())
                .build();
    }

    // ==================== 幂等落库 ====================

    /** 幂等键：账号 × 业务类型 × 业务日期 × 目标。 */
    private boolean hasSent(Long accountId, ReminderBusinessType type, LocalDate businessDate, Long targetId) {
        return notificationMapper.selectCount(new LambdaQueryWrapper<Notification>()
                .eq(Notification::getAccountId, accountId)
                .eq(Notification::getBusinessType, type)
                .eq(Notification::getBusinessDate, businessDate)
                .eq(Notification::getTargetId, targetId == null ? 0L : targetId)) > 0;
    }

    /**
     * 创建一条站内通知 + INBOX 通道投递记录（成功）。
     * 事务保护：通知与投递记录原子写入；并发由 biz_notification_delivery UK(notification_id, channel) 兜底。
     */
    @Transactional
    protected void createInboxNotification(Long accountId,
                                           ReminderBusinessType businessType,
                                           LocalDate businessDate,
                                           Long targetId,
                                           String title,
                                           String content) {
        Notification notification = new Notification();
        notification.setAccountId(accountId);
        notification.setBusinessType(businessType);
        notification.setBusinessDate(businessDate);
        notification.setTargetId(targetId == null ? 0L : targetId);
        notification.setTitle(title);
        notification.setContent(content);
        notification.setReadFlag(false);
        notificationMapper.insert(notification);

        // 在线标签页立即收到，不必等前端下一次轮询
        notificationStreamService.push(accountId, toVO(notification));

        NotificationDelivery delivery = new NotificationDelivery();
        delivery.setNotificationId(notification.getId());
        delivery.setChannel(NotificationChannel.INBOX);
        delivery.setStatus(DeliveryStatus.SUCCESS);
        delivery.setAttemptCount(1);
        delivery.setSentAt(LocalDateTime.now());
        notificationDeliveryMapper.insert(delivery);
        log.info("[notification] account={} type={} target={} 已创建站内通知",
                accountId, businessType, targetId);

        // IM 通道：账号配置了 webhook 才追加一条投递记录，事务提交后异步发送
        dispatchWebhook(accountId, notification);
    }

    /**
     * 若账号启用了 IM 机器人通道，写一条 PENDING 投递记录并发布事件。
     * <p>发送在事务提交后异步进行（{@code WebhookNotifyListener}）；
     * 发送失败只回写该投递记录状态，不影响站内信主链路。</p>
     */
    private void dispatchWebhook(Long accountId, Notification notification) {
        UserNotifySetting setting = userNotifySettingMapper.selectOne(
                new LambdaQueryWrapper<UserNotifySetting>().eq(UserNotifySetting::getAccountId, accountId));
        if (setting == null
                || !Boolean.TRUE.equals(setting.getEnabled())
                || setting.getWebhookType() == null
                || setting.getWebhookType() == WebhookType.OFF
                || setting.getWebhookUrl() == null
                || setting.getWebhookUrl().isBlank()) {
            return;
        }

        NotificationDelivery webhookDelivery = new NotificationDelivery();
        webhookDelivery.setNotificationId(notification.getId());
        webhookDelivery.setChannel(NotificationChannel.WEBHOOK);
        webhookDelivery.setStatus(DeliveryStatus.PENDING);
        webhookDelivery.setAttemptCount(0);
        notificationDeliveryMapper.insert(webhookDelivery);

        eventPublisher.publishEvent(new WebhookNotifyEvent(
                webhookDelivery.getId(),
                setting.getWebhookType(),
                setting.getWebhookUrl(),
                notification.getTitle(),
                notification.getContent()));
    }

    private List<ReminderPlan> listEnabledPlans(ReminderBusinessType type) {
        return reminderPlanMapper.selectList(new LambdaQueryWrapper<ReminderPlan>()
                .eq(ReminderPlan::getBusinessType, type)
                .eq(ReminderPlan::getEnabled, true));
    }

    // ==================== 月报汇总 ====================

    /** 月度账单汇总（单账本口径）。 */
    protected record LedgerMonthlySummary(String month, BigDecimal income, BigDecimal expense) {
    }

    /**
     * 统计某账号某账本某月的收入/支出总额（金额两位小数 HALF_UP）。
     */
    protected LedgerMonthlySummary calculateMonthlyLedgerSummary(Long accountId, Long bookId, YearMonth month) {
        LocalDate start = month.atDay(1);
        LocalDate end = month.atEndOfMonth();
        List<LedgerEntry> entries = ledgerEntryMapper.selectList(new LambdaQueryWrapper<LedgerEntry>()
                .eq(LedgerEntry::getAccountId, accountId)
                .eq(LedgerEntry::getBookId, bookId)
                .ge(LedgerEntry::getEntryDate, start)
                .le(LedgerEntry::getEntryDate, end)
                .isNull(LedgerEntry::getDeletedAt));
        BigDecimal income = BigDecimal.ZERO;
        BigDecimal expense = BigDecimal.ZERO;
        for (LedgerEntry entry : entries) {
            if (entry.getAmount() == null) {
                continue;
            }
            if (entry.getType() == LedgerType.INCOME) {
                income = income.add(entry.getAmount());
            } else if (entry.getType() == LedgerType.EXPENSE) {
                expense = expense.add(entry.getAmount());
            }
        }
        return new LedgerMonthlySummary(
                month.format(DateTimeFormatter.ofPattern("yyyy-MM")),
                safeAmount(income), safeAmount(expense));
    }

    private BigDecimal safeAmount(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_UP);
    }
}
