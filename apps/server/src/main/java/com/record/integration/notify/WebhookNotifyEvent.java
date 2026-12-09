package com.record.integration.notify;

import com.record.common.enums.WebhookType;

/**
 * 通知创建后待投递 IM 通道的事件载荷。
 * <p>由 {@code ReminderServiceImpl} 在事务内发布，{@link WebhookNotifyListener}
 * 在事务提交后异步消费（避免通知落库回滚却已外发）。</p>
 */
public record WebhookNotifyEvent(
        Long deliveryId,
        WebhookType webhookType,
        String webhookUrl,
        String title,
        String content
) {
}
