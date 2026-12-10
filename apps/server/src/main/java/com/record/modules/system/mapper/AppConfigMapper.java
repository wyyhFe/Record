package com.record.modules.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.record.modules.system.model.entity.AppConfig;
import org.apache.ibatis.annotations.Mapper;

/**
 * 站点配置 Mapper。
 */
@Mapper
public interface AppConfigMapper extends BaseMapper<AppConfig> {
}
