package com.record.modules.system.bootstrap;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.record.modules.system.mapper.AppConfigMapper;
import com.record.modules.system.model.entity.AppConfig;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 站点配置启动期引导。
 *
 * <p>Flyway 只有 V1 全量基线（不允许新增 V2+），因此新表在这里用
 * {@code CREATE TABLE IF NOT EXISTS} 幂等补齐：全新库由 V1 建表，已初始化的库由本类建表。
 * 种子配置按 {@code config_key} 判断，缺失才插入，不覆盖后台改过的值。</p>
 */
@Slf4j
@Component
@Order(20)
public class AppConfigBootstrap implements ApplicationRunner {

    private static final String CREATE_TABLE = """
            CREATE TABLE IF NOT EXISTS `sys_app_config` (
              `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
              `config_key` VARCHAR(64) NOT NULL COMMENT '配置键，唯一',
              `config_value` TEXT NULL COMMENT '配置值；i18n 类型存 JSON',
              `value_type` VARCHAR(16) NOT NULL DEFAULT 'text' COMMENT 'text/textarea/i18n/switch',
              `group_key` VARCHAR(32) NOT NULL COMMENT '分组：site/footer/explore/login',
              `label` VARCHAR(64) NOT NULL COMMENT '后台字段名',
              `hint` VARCHAR(255) NULL COMMENT '字段说明',
              `is_public` TINYINT NOT NULL DEFAULT 1 COMMENT '是否允许匿名读取',
              `sort_order` INT NOT NULL DEFAULT 0 COMMENT '同组排序',
              `created_by` BIGINT NULL,
              `created_at` DATETIME NULL,
              `updated_by` BIGINT NULL,
              `updated_at` DATETIME NULL,
              PRIMARY KEY (`id`),
              UNIQUE KEY `uk_config_key` (`config_key`)
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='站点配置'
            """;

    private final JdbcTemplate jdbcTemplate;
    private final AppConfigMapper appConfigMapper;

    public AppConfigBootstrap(JdbcTemplate jdbcTemplate, AppConfigMapper appConfigMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.appConfigMapper = appConfigMapper;
    }

    @Override
    public void run(ApplicationArguments args) {
        jdbcTemplate.execute(CREATE_TABLE);

        Set<String> existing = appConfigMapper
                .selectList(new LambdaQueryWrapper<AppConfig>().select(AppConfig::getConfigKey))
                .stream()
                .map(AppConfig::getConfigKey)
                .collect(Collectors.toSet());

        int inserted = 0;
        for (ConfigDef def : DEFAULTS) {
            if (existing.contains(def.key())) {
                continue;
            }
            AppConfig row = new AppConfig();
            row.setConfigKey(def.key());
            row.setConfigValue(def.value());
            row.setValueType(def.type());
            row.setGroupKey(def.group());
            row.setLabel(def.label());
            row.setHint(def.hint());
            row.setIsPublic(true);
            row.setSortOrder(def.sort());
            appConfigMapper.insert(row);
            inserted++;
        }
        if (inserted > 0) {
            log.info("[config-bootstrap] 新增站点配置 {} 条", inserted);
        }
    }

    /** i18n 类型的值统一存成 {"zh-CN":"…","en":"…"}。 */
    private static String i18n(String zh, String en) {
        return "{\"zh-CN\":\"" + zh + "\",\"en\":\"" + en + "\"}";
    }

    private record ConfigDef(String key, String type, String group, String label, String hint, String value, int sort) {
    }

    private static final List<ConfigDef> DEFAULTS = List.of(
            // ===== 站点信息 =====
            new ConfigDef("site.name", "i18n", "site", "站点名称",
                    "侧栏品牌、页脚与浏览器标题的站点名", i18n("记录馆", "Life Record"), 1),
            new ConfigDef("site.tagline", "i18n", "site", "副标题",
                    "侧栏品牌下方的一行说明", i18n("Life Record · 个人生活记录系统", "Life Record · Personal journal"), 2),
            new ConfigDef("site.brandMark", "text", "site", "品牌标识字",
                    "侧栏圆角标志里显示的字，建议 1 个字符", "记", 3),

            // ===== 页脚 =====
            new ConfigDef("footer.copyright", "i18n", "footer", "版权文案",
                    "支持占位符 {year}（当前年份）与 {site}（站点名称）", i18n("© {year} {site} · Life Record", "© {year} {site} · Life Record"), 1),
            new ConfigDef("footer.icp", "text", "footer", "ICP 备案号",
                    "留空则不显示", "", 2),
            new ConfigDef("footer.icpLink", "text", "footer", "备案号链接",
                    "点击备案号跳转的地址", "https://beian.miit.gov.cn/", 3),
            new ConfigDef("footer.police", "text", "footer", "公安备案号",
                    "留空则不显示", "", 4),

            // ===== 发现页 =====
            new ConfigDef("explore.welcome", "i18n", "explore", "欢迎语",
                    "发现页大标题上方的问候语，后面会拼上昵称", i18n("Hello 👋 我是", "Hello 👋 I am"), 1),
            new ConfigDef("explore.title", "i18n", "explore", "主标题",
                    "发现页 hero 区的标题", i18n("把日子过成可以回看的样子。", "Make every day worth looking back on."), 2),
            new ConfigDef("explore.subtitle", "i18n", "explore", "副标题",
                    "hero 标题下方的说明", i18n("日记、记账、打卡、纪念日与知识库，一处归档，长期可查。记录不是为了证明什么，只是让时间有迹可循。", "Diary, ledger, check-in, anniversaries and knowledge base — archived in one place. Not to prove anything, just to leave a trace."), 3),
            new ConfigDef("explore.quote", "i18n", "explore", "底部语录",
                    "发现页页脚的短句", i18n("岁月漫长，然而值得等待。", "The years are long, but worth the wait."), 4),
            new ConfigDef("explore.footerMeta", "i18n", "explore", "页脚说明",
                    "发现页页脚的第二行", i18n("Life Record · 个人生活记录系统", "Life Record · Personal journal"), 5),

            // ===== 登录弹窗 =====
            new ConfigDef("login.title", "i18n", "login", "弹窗标题",
                    "登录弹窗顶部标题", i18n("登录记录馆", "Sign in to Life Record"), 1),
            new ConfigDef("login.subtitle", "i18n", "login", "弹窗说明",
                    "标题下方的一行说明", i18n("登录后继续记录，管理员默认进入管理台。", "Continue recording after signing in. Admins land on the console."), 2),
            new ConfigDef("login.hint", "i18n", "login", "底部提示",
                    "弹窗底部的小字提示", i18n("没有账号？请先在 H5 注册；管理员账号在系统初始化时创建。", "No account yet? Register in the H5 app first."), 3),
            new ConfigDef("login.githubEnabled", "switch", "login", "GitHub 登录",
                    "关闭后登录弹窗不再显示 GitHub 按钮", "true", 4),
            new ConfigDef("login.googleEnabled", "switch", "login", "Google 登录",
                    "关闭后登录弹窗不再显示 Google 按钮", "true", 5)
    );
}
