package com.record.modules.system.service;

import com.record.modules.system.model.dto.ConfigItemRequest;
import com.record.modules.system.model.entity.AppConfig;
import com.record.modules.system.model.vo.PublicConfigVO;

import java.util.List;

/**
 * 站点配置服务。
 */
public interface AppConfigService {

    /** 匿名可读的公开配置（含版本号）。 */
    PublicConfigVO getPublicConfig();

    /** 后台全量配置。 */
    List<AppConfig> listAll();

    /** 批量保存，返回实际更新的条数。 */
    int batchUpdate(List<ConfigItemRequest> items);
}
