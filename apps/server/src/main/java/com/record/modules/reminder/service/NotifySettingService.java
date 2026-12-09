package com.record.modules.reminder.service;

import com.record.modules.reminder.model.dto.NotifySettingRequest;
import com.record.modules.reminder.model.vo.NotifySettingVO;

/**
 * 用户提醒投递设置服务（IM 机器人 webhook）。
 */
public interface NotifySettingService {

    /** 查询当前账号的投递设置；未配置时返回「关闭」的默认值。 */
    NotifySettingVO getSetting(Long accountId);

    /** 保存投递设置（upsert，一个账号一行）。 */
    NotifySettingVO saveSetting(Long accountId, NotifySettingRequest request);

    /**
     * 发送测试消息到已配置的 webhook。
     * @return true=发送成功；false=未配置或发送失败（由实现抛异常说明原因）
     */
    boolean sendTest(Long accountId);
}
