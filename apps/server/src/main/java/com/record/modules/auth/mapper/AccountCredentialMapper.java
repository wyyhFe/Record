package com.record.modules.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.record.modules.auth.model.entity.AccountCredential;
import org.apache.ibatis.annotations.Mapper;

/**
 * 登录凭证 Mapper。
 */
@Mapper
public interface AccountCredentialMapper extends BaseMapper<AccountCredential> {
}
