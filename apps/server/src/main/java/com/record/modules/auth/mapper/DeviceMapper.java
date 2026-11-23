package com.record.modules.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.record.modules.auth.model.entity.Device;
import org.apache.ibatis.annotations.Mapper;

/**
 * 登录设备 Mapper。
 */
@Mapper
public interface DeviceMapper extends BaseMapper<Device> {
}
