package com.record.integration.notify;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.record.common.config.AsyncConfig;
import com.record.common.enums.DeliveryStatus;
import com.record.modules.reminder.mapper.NotificationDeliveryMapper;
import com.record.modules.reminder.model.entity.NotificationDelivery;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.LocalDateTime;

/**
 * IM 通道投递监听器：事务提交后异步发送，并回写 biz_notification_delivery 状态。
 * <p>失败只回写 FAILED + last_error，不抛异常（站内信是主通道，IM 是增强）。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WebhookNotifyListener {

    private final WebhookSender webhookSender;
    private final NotificationDeliveryMapper notificationDeliveryMapper;

    @Async(AsyncConfig.NOTIFY_EXECUTOR)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onWebhookNotify(WebhookNotifyEvent event) {
        try {
            webhookSender.send(event.webhookType(), event.webhookUrl(), event.title(), event.content());
            markDelivery(event.deliveryId(), DeliveryStatus.SUCCESS, null);
        } catch (RuntimeException e) {
            log.warn("[webhook] 投递失败 delivery={} cause={}", event.deliveryId(), e.getMessage());
            markDelivery(event.deliveryId(), DeliveryStatus.FAILED, truncate(e.getMessage()));
        }
    }

    private void markDelivery(Long deliveryId, DeliveryStatus status, String lastError) {
        NotificationDelivery update = new NotificationDelivery();
        update.setStatus(status);
        update.setLastError(lastError);
        update.setSentAt(status == DeliveryStatus.SUCCESS ? LocalDateTime.now() : null);
        notificationDeliveryMapper.update(update, new LambdaUpdateWrapper<NotificationDelivery>()
                .eq(NotificationDelivery::getId, deliveryId)
                .setSql("attempt_count = attempt_count + 1"));
    }

    private String truncate(String message) {
        if (message == null) {
            return null;
        }
        return message.length() <= 255 ? message : message.substring(0, 255);
    }
}
