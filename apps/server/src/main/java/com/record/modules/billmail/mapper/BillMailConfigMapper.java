package com.record.modules.billmail.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.record.modules.billmail.model.entity.BillMailConfig;
import org.apache.ibatis.annotations.Mapper;

/** 账单邮箱监听配置 Mapper。 */
@Mapper
public interface BillMailConfigMapper extends BaseMapper<BillMailConfig> {
}
