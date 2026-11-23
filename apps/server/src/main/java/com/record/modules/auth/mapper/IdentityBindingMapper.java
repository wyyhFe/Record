package com.record.modules.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.record.modules.auth.model.entity.IdentityBinding;
import org.apache.ibatis.annotations.Mapper;

/**
 * 第三方身份绑定 Mapper。
 */
@Mapper
public interface IdentityBindingMapper extends BaseMapper<IdentityBinding> {
}
