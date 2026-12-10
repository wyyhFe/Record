package com.record.modules.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.record.modules.system.mapper.AppConfigMapper;
import com.record.modules.system.model.dto.ConfigItemRequest;
import com.record.modules.system.model.entity.AppConfig;
import com.record.modules.system.model.vo.PublicConfigVO;
import com.record.modules.system.service.AppConfigService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 站点配置实现：配置量很小，直接查库，不做额外缓存。
 */
@Service
public class AppConfigServiceImpl implements AppConfigService {

    private final AppConfigMapper appConfigMapper;

    public AppConfigServiceImpl(AppConfigMapper appConfigMapper) {
        this.appConfigMapper = appConfigMapper;
    }

    @Override
    public PublicConfigVO getPublicConfig() {
        List<AppConfig> rows = appConfigMapper.selectList(new LambdaQueryWrapper<AppConfig>()
                .eq(AppConfig::getIsPublic, true)
                .orderByAsc(AppConfig::getGroupKey)
                .orderByAsc(AppConfig::getSortOrder)
                .orderByAsc(AppConfig::getId));

        Map<String, String> values = new LinkedHashMap<>();
        long version = 0L;
        for (AppConfig row : rows) {
            values.put(row.getConfigKey(), row.getConfigValue());
            if (row.getUpdatedAt() != null) {
                long touched = row.getUpdatedAt().atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
                version = Math.max(version, touched);
            }
        }
        return PublicConfigVO.builder().version(version).values(values).build();
    }

    @Override
    public List<AppConfig> listAll() {
        return appConfigMapper.selectList(new LambdaQueryWrapper<AppConfig>()
                .orderByAsc(AppConfig::getGroupKey)
                .orderByAsc(AppConfig::getSortOrder)
                .orderByAsc(AppConfig::getId));
    }

    @Override
    @Transactional
    public int batchUpdate(List<ConfigItemRequest> items) {
        if (items == null || items.isEmpty()) {
            return 0;
        }
        int updated = 0;
        for (ConfigItemRequest item : items) {
            AppConfig patch = new AppConfig();
            patch.setConfigValue(item.getValue());
            // updatedAt / updatedBy 由 MybatisMetaObjectHandler 自动填充
            updated += appConfigMapper.update(patch,
                    new LambdaQueryWrapper<AppConfig>().eq(AppConfig::getConfigKey, item.getKey()));
        }
        return updated;
    }
}
