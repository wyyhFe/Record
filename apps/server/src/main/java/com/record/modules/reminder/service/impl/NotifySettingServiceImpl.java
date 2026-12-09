package com.record.modules.reminder.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.record.common.enums.WebhookType;
import com.record.common.exception.BusinessException;
import com.record.common.exception.ErrorCode;
import com.record.integration.notify.WebhookSender;
import com.record.modules.reminder.mapper.UserNotifySettingMapper;
import com.record.modules.reminder.model.dto.NotifySettingRequest;
import com.record.modules.reminder.model.entity.UserNotifySetting;
import com.record.modules.reminder.model.vo.NotifySettingVO;
import com.record.modules.reminder.service.NotifySettingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 用户提醒投递设置实现（IM 机器人 webhook）。
 */
@Service
public class NotifySettingServiceImpl implements NotifySettingService {

    private static final Logger log = LoggerFactory.getLogger(NotifySettingServiceImpl.class);

    private final UserNotifySettingMapper userNotifySettingMapper;
    private final WebhookSender webhookSender;

    public NotifySettingServiceImpl(UserNotifySettingMapper userNotifySettingMapper, WebhookSender webhookSender) {
        this.userNotifySettingMapper = userNotifySettingMapper;
        this.webhookSender = webhookSender;
    }

    @Override
    public NotifySettingVO getSetting(Long accountId) {
        UserNotifySetting setting = findByAccountId(accountId);
        if (setting == null) {
            return NotifySettingVO.builder()
                    .webhookType(WebhookType.OFF)
                    .webhookUrl(null)
                    .enabled(false)
                    .build();
        }
        return toVO(setting);
    }

    @Override
    @Transactional
    public NotifySettingVO saveSetting(Long accountId, NotifySettingRequest request) {
        WebhookType type = request.getWebhookType() == null ? WebhookType.OFF : request.getWebhookType();
        boolean enabled = Boolean.TRUE.equals(request.getEnabled());

        if (enabled && type == WebhookType.OFF) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "启用提醒通道时必须选择机器人类型");
        }
        if (enabled && (request.getWebhookUrl() == null || request.getWebhookUrl().isBlank())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "启用提醒通道时必须填写 webhook 地址");
        }

        UserNotifySetting existing = findByAccountId(accountId);
        if (existing == null) {
            UserNotifySetting entity = new UserNotifySetting();
            entity.setAccountId(accountId);
            entity.setWebhookType(type);
            entity.setWebhookUrl(trimToNull(request.getWebhookUrl()));
            entity.setEnabled(enabled);
            userNotifySettingMapper.insert(entity);
            return toVO(entity);
        }

        existing.setWebhookType(type);
        existing.setWebhookUrl(trimToNull(request.getWebhookUrl()));
        existing.setEnabled(enabled);
        userNotifySettingMapper.updateById(existing);
        return toVO(existing);
    }

    @Override
    public boolean sendTest(Long accountId) {
        UserNotifySetting setting = findByAccountId(accountId);
        if (setting == null || !Boolean.TRUE.equals(setting.getEnabled())
                || setting.getWebhookType() == null || setting.getWebhookType() == WebhookType.OFF) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "请先配置并启用提醒通道");
        }
        webhookSender.send(setting.getWebhookType(), setting.getWebhookUrl(),
                "LifeRecord 测试消息", "如果你收到这条消息，说明提醒通道配置成功。");
        log.info("[notify] account={} 测试消息已发送", accountId);
        return true;
    }

    private UserNotifySetting findByAccountId(Long accountId) {
        return userNotifySettingMapper.selectOne(new LambdaQueryWrapper<UserNotifySetting>()
                .eq(UserNotifySetting::getAccountId, accountId));
    }

    private NotifySettingVO toVO(UserNotifySetting entity) {
        return NotifySettingVO.builder()
                .webhookType(entity.getWebhookType() == null ? WebhookType.OFF : entity.getWebhookType())
                .webhookUrl(entity.getWebhookUrl())
                .enabled(Boolean.TRUE.equals(entity.getEnabled()))
                .build();
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
