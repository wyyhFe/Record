package com.record.modules.reminder.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.record.modules.reminder.model.entity.ReminderPlan;
import org.apache.ibatis.annotations.Mapper;

/** 提醒计划 Mapper。 */
@Mapper
public interface ReminderPlanMapper extends BaseMapper<ReminderPlan> {
}
