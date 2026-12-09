package com.record.modules.reminder.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.record.modules.reminder.model.entity.UserNotifySetting;
import org.apache.ibatis.annotations.Mapper;

/** 用户提醒投递设置 Mapper。 */
@Mapper
public interface UserNotifySettingMapper extends BaseMapper<UserNotifySetting> {
}
