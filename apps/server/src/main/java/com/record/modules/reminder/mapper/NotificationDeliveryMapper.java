package com.record.modules.reminder.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.record.modules.reminder.model.entity.NotificationDelivery;
import org.apache.ibatis.annotations.Mapper;

/** 通知通道投递 Mapper。 */
@Mapper
public interface NotificationDeliveryMapper extends BaseMapper<NotificationDelivery> {
}
