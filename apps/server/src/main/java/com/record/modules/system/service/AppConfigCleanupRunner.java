package com.record.modules.system.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.record.modules.system.mapper.AppConfigMapper;
import com.record.modules.system.model.entity.AppConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 站点配置清理：启动期物理删除已废弃的配置 key。
 *
 * <p>历史上 AppConfigBootstrap 预置过 17 条品牌文案配置（双语 JSON 格式），
 * 后来品牌文案改走前端 locales，配置项只保留备案号和登录开关。
 * 这里在启动时清理掉库里残留的废弃 key，避免配置页出现已不用的字段。</p>
 */
@Component
@Order(30)
public class AppConfigCleanupRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AppConfigCleanupRunner.class);

    /**
     * 已废弃的配置 key（品牌文案改走 locales 后不再需要）
     */
    private static final List<String> DEPRECATED_KEYS = List.of(
            "site.name",
            "site.tagline",
            "site.brandMark",
            "footer.copyright",
            "explore.welcome",
            "explore.title",
            "explore.subtitle",
            "explore.quote",
            "explore.footerMeta",
            "login.title",
            "login.subtitle",
            "login.hint"
    );

    private final AppConfigMapper appConfigMapper;

    public AppConfigCleanupRunner(AppConfigMapper appConfigMapper) {
        this.appConfigMapper = appConfigMapper;
    }

    @Override
    public void run(ApplicationArguments args) {
        int deleted = appConfigMapper.delete(new LambdaQueryWrapper<AppConfig>()
                .in(AppConfig::getConfigKey, DEPRECATED_KEYS));
        if (deleted > 0) {
            log.info("[config-cleanup] 清理废弃站点配置 {} 条", deleted);
        }
    }
}
