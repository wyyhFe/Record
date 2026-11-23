package com.record.modules.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.record.modules.auth.model.entity.AccountClaimLog;
import org.apache.ibatis.annotations.Mapper;

/**
 * 幽灵账号收养审计 Mapper。
 */
@Mapper
public interface AccountClaimLogMapper extends BaseMapper<AccountClaimLog> {
}
