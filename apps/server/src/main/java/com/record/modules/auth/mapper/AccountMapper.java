package com.record.modules.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.record.modules.auth.model.entity.Account;
import org.apache.ibatis.annotations.Mapper;

/**
 * 账号 Mapper。
 */
@Mapper
public interface AccountMapper extends BaseMapper<Account> {
}
