-- =====================================================================
-- lifeRecord V1__baseline.sql
-- 新库 recordlife 全量基底（全新部署，不迁数据）
-- =====================================================================
-- 设计说明：
--   账号模型  sys_account（纯档案，无任何登录凭证/平台字段）
--             + sys_credential（登录标识：PHONE/EMAIL/USERNAME）
--             + sys_identity_binding（第三方绑定：GITHUB/GOOGLE）
--             + sys_device（多端会话，Redis key = record:session:{accountId}:{deviceId}）
--             + sys_account_claim_log（幽灵账号收养审计）
--             密码为账号属性（password_hash，手机号/用户名登录共用），不占凭证行
--   枚举    全部 TINYINT + 应用层 Java enum（MyBatis-Plus @EnumValue）；
--             统一枚举标准：DB TINYINT = API JSON int = 查询参数 int，全链路一份 code
--             （CodeEnum 接口 + @JsonValue + @JsonCreator fromCode + WebMvcConfig 转换器）；
--             库内不加枚举 CHECK（MySQL 8 加值只能 DROP+ADD 重建）
--   提醒    biz_reminder_plan（开关）/ biz_notification（站内信实体）
--             / biz_notification_delivery（通道投递记录）
--   回收站  resource_type 仅 DIARY（打卡任务/纪念日不进回收站，仅日记可回收）
--   菜单    sys_menu（meta JSON 承载 title/icon/rank/showLink/keepAlive/layout）；
--             权限口径 = sys_account.is_admin + sys_account_menu（按账号分配）
--   菜单权限 provider 用 VARCHAR（GITHUB/GOOGLE 为外部稳定契约，不做内部枚举）
--   外键    仅 sys_* 关系表与 notification→delivery 建 FK；biz_* 业务表沿用
--             应用层完整性（规避软删/回收站流程与 FK 冲突）
-- =====================================================================
-- 枚举取值对照（B 阶段 Java enum 与此严格一致）：
--   CommonStatus            1=ENABLED, 0=DISABLED
--   GenderType              0=UNKNOWN, 1=MALE, 2=FEMALE
--   VisibilityType(日记)     1=PRIVATE, 2=PUBLIC（共享已下线）
--   KnowledgeVisibility     1=PRIVATE, 2=PUBLIC
--   TagModuleType           1=DIARY
--   LocationSourceType      1=CURRENT, 2=MANUAL
--   DiaryMediaType          1=IMAGE, 2=VIDEO, 3=AUDIO
--   CheckinMediaType        1=IMAGE
--   ResourceType(回收站)     1=DIARY
--   ReminderBusinessType    1=DIARY_DAILY, 2=MEMORIAL_DAY
--   NotificationChannel     1=INBOX, 2=EMAIL, 3=APP_PUSH
--   DeliveryStatus          1=PENDING, 2=SUCCESS, 3=FAILED
--   KnowledgeSourceType     1=UPLOAD, 2=URL, 3=MANUAL
--   KnowledgeDocStatus      1=PENDING, 2=PARSING, 3=VECTORIZED, 4=FAILED
--   ChunkTaskType           1=PARSE, 2=EMBED, 3=REINDEX, 4=DELETE_VECTOR
--   ChunkTaskStatus         1=PENDING, 2=RUNNING, 3=SUCCESS, 4=FAILED
--   KnowledgeChunkStatus    1=PENDING, 2=VECTORIZED, 3=FAILED
--   MedalCategory           1=STREAK, 2=TOTAL, 3=TIME, 4=SPECIAL
--   MenuType                1=DIRECTORY, 2=PAGE, 3=BUTTON
--   CredentialType          1=PHONE, 2=EMAIL, 3=USERNAME
--   DevicePlatform          1=WEB, 2=ADMIN, 3=ANDROID
-- =====================================================================

-- =====================================================================
-- 部署引导：Flyway 只负责建表，不负责建库（连接的库必须先存在）。
-- 两种方式二选一：
--   方式一（推荐，已配置）：JDBC URL 加参数 createDatabaseIfNotExist=true，
--     首次启动应用时驱动自动建库，随后 Flyway 自动执行本文件。
--   方式二（手工建库）：
--     mysql -h <host> -u root -p
--     CREATE DATABASE IF NOT EXISTS recordlife
--       DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
-- =====================================================================

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- =====================================================================
-- 一、账号体系
-- =====================================================================

-- 账号表（纯档案；登录凭证在 sys_credential，第三方绑定在 sys_identity_binding）
CREATE TABLE `sys_account` (
  `id` BIGINT NOT NULL COMMENT '账号 ID',
  `nickname` VARCHAR(64) NOT NULL COMMENT '昵称',
  `avatar_path` VARCHAR(255) DEFAULT NULL COMMENT '头像路径',
  `gender` TINYINT NOT NULL DEFAULT 0 COMMENT '性别：0=UNKNOWN 1=MALE 2=FEMALE',
  `birthday` DATE DEFAULT NULL COMMENT '生日',
  `signature` VARCHAR(255) DEFAULT NULL COMMENT '个性签名',
  `password_hash` VARCHAR(255) DEFAULT NULL COMMENT '登录密码哈希（BCrypt），手机号/用户名登录共用；NULL=未设置密码',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态：1=ENABLED 0=DISABLED',
  `timezone` VARCHAR(64) NOT NULL DEFAULT 'Asia/Shanghai' COMMENT '业务时区（用户手动设置，打卡/那年今日/提醒日期口径）',
  `display_tz` VARCHAR(64) DEFAULT NULL COMMENT '最近一次客户端展示时区（登录时探测更新，仅展示参考）',
  `merged_into_account_id` BIGINT DEFAULT NULL COMMENT '若账号被合并，此字段保存目标账号 ID（审计链路）',
  `is_admin` TINYINT NOT NULL DEFAULT 0 COMMENT '是否系统管理员：1=管理员（全菜单+系统管理）0=普通用户（按 sys_account_menu 分配菜单）',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `created_by` BIGINT NOT NULL DEFAULT 0 COMMENT '创建人账号 ID，系统任务写 0',
  `updated_by` BIGINT NOT NULL DEFAULT 0 COMMENT '更新人账号 ID，系统任务写 0',
  PRIMARY KEY (`id`),
  KEY `idx_account_merged_into` (`merged_into_account_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='账号表';

-- 登录凭证表（一个登录标识一行；password_hash 在 sys_account 上）
CREATE TABLE `sys_credential` (
  `id` BIGINT NOT NULL COMMENT '主键 ID',
  `account_id` BIGINT NOT NULL COMMENT '关联 sys_account.id',
  `credential_type` TINYINT NOT NULL COMMENT '凭证类型：1=PHONE 2=EMAIL 3=USERNAME',
  `identifier` VARCHAR(64) NOT NULL COMMENT '标识值（手机号/邮箱/用户名，规范化后存储）',
  `bound_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '绑定时间',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态：1=ENABLED 0=DISABLED',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `created_by` BIGINT NOT NULL DEFAULT 0 COMMENT '创建人账号 ID，系统任务写 0',
  `updated_by` BIGINT NOT NULL DEFAULT 0 COMMENT '更新人账号 ID，系统任务写 0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_credential_identifier` (`credential_type`, `identifier`),
  KEY `idx_credential_account` (`account_id`),
  CONSTRAINT `fk_credential_account` FOREIGN KEY (`account_id`) REFERENCES `sys_account` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='账号登录凭证表';

-- 第三方身份绑定表（OAuth 登录/绑定共用；同平台一处绑定 per 账号）
CREATE TABLE `sys_identity_binding` (
  `id` BIGINT NOT NULL COMMENT '主键 ID',
  `account_id` BIGINT NOT NULL COMMENT '关联 sys_account.id',
  `provider` VARCHAR(32) NOT NULL COMMENT '第三方平台：GITHUB / GOOGLE（外部稳定契约，字符串存储）',
  `provider_user_id` VARCHAR(128) NOT NULL COMMENT '第三方平台用户唯一 ID',
  `nickname` VARCHAR(64) DEFAULT NULL COMMENT '绑定时第三方平台昵称快照',
  `avatar_url` VARCHAR(512) DEFAULT NULL COMMENT '绑定时第三方平台头像快照',
  `bound_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '绑定时间',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态：0=禁用 1=启用',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `created_by` BIGINT NOT NULL DEFAULT 0 COMMENT '创建人账号 ID，系统任务写 0',
  `updated_by` BIGINT NOT NULL DEFAULT 0 COMMENT '更新人账号 ID，系统任务写 0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_provider_user` (`provider`, `provider_user_id`),
  UNIQUE KEY `uk_account_provider` (`account_id`, `provider`),
  KEY `idx_binding_account` (`account_id`),
  CONSTRAINT `fk_binding_account` FOREIGN KEY (`account_id`) REFERENCES `sys_account` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='账号第三方身份绑定表';

-- 幽灵账号收养审计表（OAuth 先行登录产生的空账号被正式账号认领时记录）
CREATE TABLE `sys_account_claim_log` (
  `id` BIGINT NOT NULL COMMENT '主键 ID',
  `orphan_account_id` BIGINT NOT NULL COMMENT '被收养的幽灵账号 ID（收养后置 MERGED）',
  `target_account_id` BIGINT NOT NULL COMMENT '认领方账号 ID',
  `provider` VARCHAR(32) NOT NULL COMMENT '收养的第三方平台：GITHUB / GOOGLE',
  `provider_user_id` VARCHAR(128) NOT NULL COMMENT '收养的第三方平台用户 ID',
  `claimed_at` DATETIME NOT NULL COMMENT '收养时间',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_claim_orphan` (`orphan_account_id`),
  KEY `idx_claim_target` (`target_account_id`),
  CONSTRAINT `fk_claim_orphan` FOREIGN KEY (`orphan_account_id`) REFERENCES `sys_account` (`id`),
  CONSTRAINT `fk_claim_target` FOREIGN KEY (`target_account_id`) REFERENCES `sys_account` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='幽灵账号收养审计表';

-- 设备表（多端会话锚点；Redis 会话 key = record:session:{accountId}:{deviceId}）
CREATE TABLE `sys_device` (
  `id` BIGINT NOT NULL COMMENT '主键 ID',
  `account_id` BIGINT NOT NULL COMMENT '关联 sys_account.id',
  `device_key` VARCHAR(64) NOT NULL COMMENT '设备标识（客户端生成 UUID，登录时携带）',
  `device_name` VARCHAR(64) DEFAULT NULL COMMENT '设备名称（如 iPhone Chrome）',
  `platform` TINYINT NOT NULL DEFAULT 1 COMMENT '平台：1=WEB 2=ADMIN 3=ANDROID',
  `last_login_at` DATETIME DEFAULT NULL COMMENT '最近登录时间',
  `last_ip` VARCHAR(45) DEFAULT NULL COMMENT '最近登录 IP（IPv6 最长 45）',
  `user_agent` VARCHAR(256) DEFAULT NULL COMMENT 'User-Agent 原文（登录追溯用，可空）',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态：1=ENABLED 0=DISABLED（禁用后该设备会话失效）',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `created_by` BIGINT NOT NULL DEFAULT 0 COMMENT '创建人账号 ID，系统任务写 0',
  `updated_by` BIGINT NOT NULL DEFAULT 0 COMMENT '更新人账号 ID，系统任务写 0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_account_device` (`account_id`, `device_key`),
  CONSTRAINT `fk_device_account` FOREIGN KEY (`account_id`) REFERENCES `sys_account` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='登录设备表';

-- 会话存 Redis（key = record:session:{accountId}:{deviceId}，Hash: sid + refreshToken，
-- TTL = refreshTokenExpireDays），不落库。refresh/logout 必须携带 deviceId。

-- =====================================================================
-- 二、系统权限（菜单按账号分配；无角色表）
-- =====================================================================

-- 菜单最终态：meta JSON 承载 title/icon/rank/showLink/keepAlive/layout
-- 权限口径：sys_account.is_admin=1 直通全部；普通用户 C 端菜单全量可见，
-- 管理台菜单按 sys_account_menu 逐账号分配（服务端自动补齐祖先目录）
CREATE TABLE `sys_menu` (
  `id` BIGINT NOT NULL COMMENT '菜单 ID',
  `parent_id` BIGINT DEFAULT NULL COMMENT '父菜单 ID（NULL 为顶级）',
  `name` VARCHAR(64) NOT NULL COMMENT '路由 name（唯一标识）',
  `path` VARCHAR(256) NOT NULL COMMENT '路由 path',
  `component` VARCHAR(256) DEFAULT NULL COMMENT '前端组件路径（如 business/diary/index）',
  `redirect` VARCHAR(256) DEFAULT NULL COMMENT '重定向路径',
  `meta` JSON DEFAULT NULL COMMENT '路由元信息（JSON：title/icon/rank/showLink/keepAlive/layout）',
  `menu_type` TINYINT NOT NULL DEFAULT 2 COMMENT '类型：1=DIRECTORY 2=PAGE 3=BUTTON',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态：1=ENABLED 0=DISABLED',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `created_by` BIGINT DEFAULT NULL COMMENT '创建人账号 ID',
  `updated_by` BIGINT DEFAULT NULL COMMENT '更新人账号 ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sys_menu_name` (`name`),
  KEY `idx_sys_menu_parent_id` (`parent_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='系统菜单表';

-- 账号-菜单分配（普通用户进后台的可见管理台菜单；管理员不需要行，直通全部）
CREATE TABLE `sys_account_menu` (
  `id` BIGINT NOT NULL COMMENT '主键 ID',
  `account_id` BIGINT NOT NULL COMMENT '账号 ID（sys_account.id）',
  `menu_id` BIGINT NOT NULL COMMENT '菜单 ID（sys_menu.id）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sys_account_menu` (`account_id`, `menu_id`),
  KEY `idx_sys_account_menu_menu_id` (`menu_id`),
  CONSTRAINT `fk_account_menu_account` FOREIGN KEY (`account_id`) REFERENCES `sys_account` (`id`),
  CONSTRAINT `fk_account_menu_menu` FOREIGN KEY (`menu_id`) REFERENCES `sys_menu` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='账号-菜单分配表';

-- 站点配置：后台可维护的非翻译类配置（备案号、开关等；品牌文案走前端 locales）
CREATE TABLE IF NOT EXISTS `sys_app_config` (
  `id`           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  `config_key`   VARCHAR(64)  NOT NULL COMMENT '配置键，唯一',
  `config_value` TEXT         NULL     COMMENT '配置值（标量字符串）',
  `value_type`   VARCHAR(16)  NOT NULL DEFAULT 'text' COMMENT 'text/switch',
  `group_key`    VARCHAR(32)  NOT NULL COMMENT '分组：footer/login',
  `label`        VARCHAR(64)  NOT NULL COMMENT '后台字段名',
  `hint`         VARCHAR(255) NULL     COMMENT '字段说明',
  `is_public`    TINYINT      NOT NULL DEFAULT 1 COMMENT '是否允许匿名读取',
  `sort_order`   INT          NOT NULL DEFAULT 0 COMMENT '同组排序',
  `created_by`   BIGINT       NULL,
  `created_at`   DATETIME     NULL,
  `updated_by`   BIGINT       NULL,
  `updated_at`   DATETIME     NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_config_key` (`config_key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='站点配置';

-- 种子：菜单（系统管理 + 业务 + 运营 + AI 配置 + C 端形态全量终态）
-- 说明：Home/Dashboard(id=1,2) 不入库（admin 前端 home.ts 静态提供）。
-- 权限口径：is_admin=1 直通全部；普通用户 C 端(layout=user)全量可见，
-- 管理台菜单由 sys_account_menu 逐账号分配（后台用户管理页操作）。
-- 系统管理员由 app.security.admin-phone 在启动时提权（本地配 application-local.yaml，生产配 ADMIN_PHONE）。
INSERT INTO `sys_menu` (`id`, `parent_id`, `name`, `path`, `component`, `redirect`, `meta`, `menu_type`, `status`) VALUES
-- 系统管理目录与子页
(20, NULL, 'System',       '/system',      NULL,                   '/system/menu', '{"title":"系统管理","icon":"ep:setting","rank":99,"showLink":true}', 1, 1),
(21, 20,   'MenuManage',   '/system/menu', '/system/menu/index',   NULL,           '{"title":"菜单管理","icon":"ep:menu","rank":1,"showLink":true}',     2, 1),
(23, 20,   'UserManage',   '/system/user', '/system/user/index',   NULL,           '{"title":"用户管理","icon":"ep:avatar","rank":3,"showLink":true}',   2, 1),
(110, 20,  'SiteConfig',    '/system/config', 'system/config/index', NULL,          '{"title":"站点配置","icon":"ep:setting","rank":9,"showLink":true,"showParent":true}', 2, 1),
-- 业务顶级目录（/diary /checkin /memorial /knowledge）
(30, NULL, 'DiaryDir',     '/diary',     NULL, '/diary/list',     '{"title":"日记管理","icon":"ep:notebook","rank":10,"showLink":true}', 1, 1),
(31, NULL, 'CheckinDir',   '/checkin',   NULL, '/checkin/list',   '{"title":"打卡管理","icon":"ep:checked","rank":11,"showLink":true}', 1, 1),
(32, NULL, 'MemorialDir',  '/memorial',  NULL, '/memorial/list',  '{"title":"纪念日管理","icon":"ep:calendar","rank":12,"showLink":true}', 1, 1),
(34, NULL, 'KnowledgeDir', '/knowledge', NULL, '/knowledge/list', '{"title":"知识库管理","icon":"ep:collection","rank":14,"showLink":true}', 1, 1),
-- 业务页面（component 无前导斜杠，与 admin 前端动态路由解析一致）
(40, 30, 'DiaryList',        '/diary/list',        'business/diary/index',        NULL, '{"title":"日记列表","rank":1,"showLink":true,"showParent":true}', 2, 1),
(41, 31, 'CheckinList',      '/checkin/list',      'business/checkin/index',      NULL, '{"title":"打卡列表","rank":1,"showLink":true,"showParent":true}', 2, 1),
(42, 32, 'MemorialList',     '/memorial/list',     'business/memorial/index',     NULL, '{"title":"纪念日列表","rank":1,"showLink":true,"showParent":true}', 2, 1),
(44, 34, 'KnowledgeList',    '/knowledge/list',    'business/knowledge/index',    NULL, '{"title":"知识库列表","rank":1,"showLink":true,"showParent":true}', 2, 1),
(45, 34, 'KnowledgeRag',     '/knowledge/rag',     'business/knowledge/rag/index', NULL, '{"title":"RAG 分析","rank":2,"showLink":true,"showParent":true}', 2, 1),
(46, 34, 'KnowledgeDetail',  '/knowledge/detail',  'business/knowledge/detail/index', NULL, '{"title":"文档管理","rank":99,"showLink":false}', 2, 1),
-- AI 配置
(50, NULL, 'AiDir',          '/ai',         NULL,                   '/ai/providers', '{"title":"AI 配置","icon":"ep:cpu","rank":15,"showLink":true}', 1, 1),
(51, 50,   'AiProviderList', '/ai/providers', 'business/ai-provider/index',     NULL,    '{"title":"模型供应商","icon":"ep:cpu","rank":1,"showLink":true,"showParent":true}', 2, 1),
-- 运营（回收站 / 标签 / 提醒与通知）
(60, NULL, 'OpsDir',         '/ops',        NULL,                   '/ops/recycle',  '{"title":"运营","icon":"ep:files","rank":16,"showLink":true}', 1, 1),
(61, 60,   'RecycleBin',     '/ops/recycle', 'business/recycle/index',          NULL,    '{"title":"回收站","icon":"ep:delete","rank":1,"showLink":true,"showParent":true}', 2, 1),
(62, 60,   'TagLibrary',     '/ops/tags',    'business/tags/index',             NULL,    '{"title":"标签库","icon":"ep:price-tag","rank":2,"showLink":true,"showParent":true}', 2, 1),
(63, 60,   'ReminderCenter', '/ops/reminder','business/reminder/index',         NULL,    '{"title":"提醒与通知","icon":"ep:bell","rank":3,"showLink":true,"showParent":true}', 2, 1),
-- C 端形态（普通用户自己的记录；meta.layout=user 由前端分壳层展示）
(100, NULL, 'MeHome',         '/me/home',         'user-center/home/index',         NULL, '{"title":"今天","icon":"ep:sunny","rank":1,"showLink":true,"layout":"user"}', 2, 1),
(101, NULL, 'MeDiary',        '/me/diary',        'user-center/diary/index',        NULL, '{"title":"日记","icon":"ep:notebook","rank":2,"showLink":true,"layout":"user"}', 2, 1),
(103, NULL, 'MeCheckin',      '/me/checkin',       'user-center/checkin/index',      NULL, '{"title":"打卡","icon":"ep:checked","rank":4,"showLink":true,"layout":"user"}', 2, 1),
(104, NULL, 'MeMemorial',     '/me/memorial',     'user-center/memorial/index',     NULL, '{"title":"纪念日","icon":"ep:calendar","rank":5,"showLink":true,"layout":"user"}', 2, 1),
(105, NULL, 'MeKnowledge',    '/me/knowledge',    'user-center/knowledge/index',    NULL, '{"title":"知识库","icon":"ep:collection","rank":6,"showLink":true,"layout":"user"}', 2, 1),
(107, NULL, 'MeAi',           '/me/ai',           'user-center/ai/index',           NULL, '{"title":"AI 助手","icon":"ep:magic-stick","rank":7,"showLink":true,"layout":"user"}', 2, 1),
(108, NULL, 'MeFootprint',    '/me/footprint',    'user-center/footprint/index',    NULL, '{"title":"足迹","icon":"ep:location","rank":8,"showLink":true,"layout":"user"}', 2, 1),
(109, NULL, 'MeNotifications','/me/notifications','user-center/notifications/index',NULL,'{"title":"消息中心","icon":"ep:bell","rank":9,"showLink":true,"layout":"user"}', 2, 1),
(106, NULL, 'MeProfile',      '/me/profile',       'user-center/profile/index',     NULL, '{"title":"我的","icon":"ep:user","rank":10,"showLink":true,"layout":"user"}', 2, 1);

-- =====================================================================
-- 三、标签体系
-- =====================================================================

CREATE TABLE `biz_tag_template` (
  `id` BIGINT NOT NULL COMMENT '模板 ID',
  `name` VARCHAR(64) NOT NULL COMMENT '模板名称',
  `color` VARCHAR(32) DEFAULT NULL COMMENT '模板颜色',
  `icon` VARCHAR(64) DEFAULT NULL COMMENT '模板图标',
  `module_type` TINYINT NOT NULL COMMENT '所属模块：1=DIARY',
  `sort_order` INT NOT NULL DEFAULT 0 COMMENT '排序值',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态：1=ENABLED 0=DISABLED',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `created_by` BIGINT NOT NULL DEFAULT 0 COMMENT '创建人账号 ID，系统任务写 0',
  `updated_by` BIGINT NOT NULL DEFAULT 0 COMMENT '更新人账号 ID，系统任务写 0',
  PRIMARY KEY (`id`),
  KEY `idx_tag_template_module_status` (`module_type`, `status`, `sort_order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='系统标签模板表';

CREATE TABLE `biz_user_tag` (
  `id` BIGINT NOT NULL COMMENT '标签 ID',
  `account_id` BIGINT NOT NULL COMMENT '所属账号 ID',
  `template_id` BIGINT DEFAULT NULL COMMENT '来源模板 ID',
  `name` VARCHAR(64) NOT NULL COMMENT '标签名称',
  `color` VARCHAR(32) DEFAULT NULL COMMENT '标签颜色',
  `icon` VARCHAR(64) DEFAULT NULL COMMENT '标签图标',
  `module_type` TINYINT NOT NULL COMMENT '所属模块：1=DIARY',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `created_by` BIGINT NOT NULL DEFAULT 0 COMMENT '创建人账号 ID，系统任务写 0',
  `updated_by` BIGINT NOT NULL DEFAULT 0 COMMENT '更新人账号 ID，系统任务写 0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_tag_account_module_name` (`account_id`, `module_type`, `name`),
  KEY `idx_user_tag_template` (`template_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='账号标签表';

-- =====================================================================
-- 四、日记
-- =====================================================================

CREATE TABLE `biz_diary` (
  `id` BIGINT NOT NULL COMMENT '日记 ID',
  `account_id` BIGINT NOT NULL COMMENT '所属账号 ID',
  `title` VARCHAR(128) NOT NULL COMMENT '标题',
  `content` TEXT NOT NULL COMMENT '正文内容',
  `record_date` DATE NOT NULL COMMENT '记录日期（业务时区口径）',
  `weather` VARCHAR(32) DEFAULT NULL COMMENT '天气',
  `mood` VARCHAR(32) DEFAULT NULL COMMENT '心情',
  `visibility` TINYINT NOT NULL DEFAULT 1 COMMENT '可见范围：1=PRIVATE 2=PUBLIC',
  `location_name` VARCHAR(128) DEFAULT NULL COMMENT '地点名称',
  `address` VARCHAR(255) DEFAULT NULL COMMENT '完整地址',
  `province` VARCHAR(64) DEFAULT NULL COMMENT '省份',
  `city` VARCHAR(64) DEFAULT NULL COMMENT '城市',
  `district` VARCHAR(64) DEFAULT NULL COMMENT '区县',
  `latitude` DOUBLE DEFAULT NULL COMMENT '纬度',
  `longitude` DOUBLE DEFAULT NULL COMMENT '经度',
  `location_source_type` TINYINT DEFAULT NULL COMMENT '定位来源：1=CURRENT 2=MANUAL',
  `like_count` INT NOT NULL DEFAULT 0 COMMENT '点赞数',
  `comment_count` INT NOT NULL DEFAULT 0 COMMENT '评论数',
  `view_count` INT NOT NULL DEFAULT 0 COMMENT '浏览次数',
  `deleted_at` DATETIME DEFAULT NULL COMMENT '软删除时间',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `created_by` BIGINT NOT NULL DEFAULT 0 COMMENT '创建人账号 ID，系统任务写 0',
  `updated_by` BIGINT NOT NULL DEFAULT 0 COMMENT '更新人账号 ID，系统任务写 0',
  PRIMARY KEY (`id`),
  KEY `idx_diary_account_record_date` (`account_id`, `record_date`),
  KEY `idx_diary_account_deleted_at` (`account_id`, `deleted_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='日记表';

CREATE TABLE `biz_diary_media` (
  `id` BIGINT NOT NULL COMMENT '主键 ID',
  `diary_id` BIGINT NOT NULL COMMENT '日记 ID',
  `media_type` TINYINT NOT NULL COMMENT '附件类型：1=IMAGE 2=VIDEO 3=AUDIO',
  `file_path` VARCHAR(255) NOT NULL COMMENT '文件相对路径',
  `sort_order` INT NOT NULL DEFAULT 0 COMMENT '排序值',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `created_by` BIGINT NOT NULL DEFAULT 0 COMMENT '创建人账号 ID，系统任务写 0',
  `updated_by` BIGINT NOT NULL DEFAULT 0 COMMENT '更新人账号 ID，系统任务写 0',
  PRIMARY KEY (`id`),
  KEY `idx_diary_media_diary` (`diary_id`, `sort_order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='日记附件表';

CREATE TABLE `biz_diary_tag_rel` (
  `id` BIGINT NOT NULL COMMENT '主键 ID',
  `diary_id` BIGINT NOT NULL COMMENT '日记 ID',
  `tag_id` BIGINT NOT NULL COMMENT '标签 ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_diary_tag_rel` (`diary_id`, `tag_id`),
  KEY `idx_diary_tag_rel_tag` (`tag_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='日记与标签关联表';

CREATE TABLE `biz_diary_comment` (
  `id` BIGINT NOT NULL COMMENT '评论 ID',
  `diary_id` BIGINT NOT NULL COMMENT '日记 ID',
  `account_id` BIGINT NOT NULL COMMENT '评论账号 ID',
  `parent_id` BIGINT DEFAULT NULL COMMENT '父评论 ID，顶级评论为空',
  `content` VARCHAR(500) NOT NULL COMMENT '评论内容',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `created_by` BIGINT NOT NULL DEFAULT 0 COMMENT '创建人账号 ID，系统任务写 0',
  `updated_by` BIGINT NOT NULL DEFAULT 0 COMMENT '更新人账号 ID，系统任务写 0',
  PRIMARY KEY (`id`),
  KEY `idx_diary_comment_diary` (`diary_id`, `created_at`),
  KEY `idx_diary_comment_parent` (`parent_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='日记评论表';

CREATE TABLE `biz_diary_like` (
  `id` BIGINT NOT NULL COMMENT '主键 ID',
  `diary_id` BIGINT NOT NULL COMMENT '日记 ID',
  `account_id` BIGINT NOT NULL COMMENT '点赞账号 ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_diary_like_diary_account` (`diary_id`, `account_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='日记点赞表';

-- =====================================================================
-- 五、打卡
-- =====================================================================

CREATE TABLE `biz_checkin_task` (
  `id` BIGINT NOT NULL COMMENT '任务 ID',
  `account_id` BIGINT NOT NULL COMMENT '所属账号 ID',
  `name` VARCHAR(128) NOT NULL COMMENT '任务名称',
  `description` VARCHAR(255) DEFAULT NULL COMMENT '任务描述',
  `start_date` DATE NOT NULL COMMENT '开始日期（业务时区口径）',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态：1=ENABLED 0=DISABLED',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `created_by` BIGINT NOT NULL DEFAULT 0 COMMENT '创建人账号 ID，系统任务写 0',
  `updated_by` BIGINT NOT NULL DEFAULT 0 COMMENT '更新人账号 ID，系统任务写 0',
  PRIMARY KEY (`id`),
  KEY `idx_checkin_task_account_status` (`account_id`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='打卡任务表';

CREATE TABLE `biz_checkin_record` (
  `id` BIGINT NOT NULL COMMENT '打卡记录 ID',
  `task_id` BIGINT NOT NULL COMMENT '任务 ID',
  `account_id` BIGINT NOT NULL COMMENT '打卡账号 ID',
  `checkin_date` DATE NOT NULL COMMENT '打卡业务日期（业务时区口径）',
  `checked_at` DATETIME NOT NULL COMMENT '实际打卡时间',
  `remark` VARCHAR(255) DEFAULT NULL COMMENT '打卡备注',
  `mood` VARCHAR(8) DEFAULT NULL COMMENT '打卡心情 Emoji',
  `is_mend` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否补卡：0-正常打卡 1-补卡',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `created_by` BIGINT NOT NULL DEFAULT 0 COMMENT '创建人账号 ID，系统任务写 0',
  `updated_by` BIGINT NOT NULL DEFAULT 0 COMMENT '更新人账号 ID，系统任务写 0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_checkin_record_task_account_date` (`task_id`, `account_id`, `checkin_date`),
  KEY `idx_checkin_record_account_date` (`account_id`, `checkin_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='打卡记录表';

CREATE TABLE `biz_checkin_tag` (
  `id` BIGINT NOT NULL COMMENT '标签 ID',
  `account_id` BIGINT DEFAULT NULL COMMENT '账号 ID（系统预设为 NULL）',
  `name` VARCHAR(32) NOT NULL COMMENT '标签名称',
  `icon` VARCHAR(8) DEFAULT NULL COMMENT '标签图标 Emoji',
  `is_system` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否系统预设',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_tag_account` (`account_id`),
  KEY `idx_tag_system` (`is_system`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='打卡标签定义表';

CREATE TABLE `biz_checkin_record_tag` (
  `id` BIGINT NOT NULL COMMENT '记录 ID',
  `record_id` BIGINT NOT NULL COMMENT '打卡记录 ID',
  `tag_id` BIGINT NOT NULL COMMENT '标签 ID',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_record_tag` (`record_id`, `tag_id`),
  KEY `idx_record_tag_tag` (`tag_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='打卡记录与标签关联表';

CREATE TABLE `biz_checkin_media` (
  `id` BIGINT NOT NULL COMMENT '主键 ID',
  `record_id` BIGINT NOT NULL COMMENT '打卡记录 ID',
  `media_type` TINYINT NOT NULL COMMENT '附件类型：1=IMAGE',
  `file_path` VARCHAR(255) NOT NULL COMMENT '文件相对路径',
  `sort_order` INT NOT NULL DEFAULT 0 COMMENT '排序值',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `created_by` BIGINT NOT NULL DEFAULT 0 COMMENT '创建人账号 ID，系统任务写 0',
  `updated_by` BIGINT NOT NULL DEFAULT 0 COMMENT '更新人账号 ID，系统任务写 0',
  PRIMARY KEY (`id`),
  KEY `idx_checkin_media_record` (`record_id`, `sort_order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='打卡附件表';

-- =====================================================================
-- 六、纪念日 / 回收站
-- =====================================================================

CREATE TABLE `biz_memorial_day` (
  `id` BIGINT NOT NULL COMMENT '纪念日 ID',
  `account_id` BIGINT NOT NULL COMMENT '所属账号 ID',
  `title` VARCHAR(128) NOT NULL COMMENT '标题',
  `type` VARCHAR(32) DEFAULT NULL COMMENT '纪念日类型（自由文本）',
  `memorial_date` DATE NOT NULL COMMENT '纪念日期（业务时区口径）',
  `annual_repeat` TINYINT(1) NOT NULL DEFAULT 1 COMMENT '是否每年重复',
  `remark` VARCHAR(255) DEFAULT NULL COMMENT '备注',
  `remind_at` DATETIME DEFAULT NULL COMMENT '提醒时间',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态：1=ENABLED 0=DISABLED',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `created_by` BIGINT NOT NULL DEFAULT 0 COMMENT '创建人账号 ID，系统任务写 0',
  `updated_by` BIGINT NOT NULL DEFAULT 0 COMMENT '更新人账号 ID，系统任务写 0',
  PRIMARY KEY (`id`),
  KEY `idx_memorial_day_account_date` (`account_id`, `memorial_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='纪念日表';

-- resource_type：打卡任务/纪念日不进回收站（业务规则），仅日记可回收
CREATE TABLE `biz_recycle_bin` (
  `id` BIGINT NOT NULL COMMENT '回收站记录 ID',
  `account_id` BIGINT NOT NULL COMMENT '所属账号 ID',
  `resource_type` TINYINT NOT NULL COMMENT '资源类型：1=DIARY（打卡任务/纪念日不进回收站，仅日记可回收）',
  `resource_id` BIGINT NOT NULL COMMENT '资源 ID',
  `deleted_at` DATETIME NOT NULL COMMENT '删除时间',
  `expire_at` DATETIME NOT NULL COMMENT '过期时间（过期物理清理）',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `created_by` BIGINT NOT NULL DEFAULT 0 COMMENT '创建人账号 ID，系统任务写 0',
  `updated_by` BIGINT NOT NULL DEFAULT 0 COMMENT '更新人账号 ID，系统任务写 0',
  PRIMARY KEY (`id`),
  KEY `idx_recycle_bin_account_expire` (`account_id`, `expire_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='回收站表';

-- =====================================================================
-- 七、提醒（三表拆分：plan 开关 / notification 站内信 / delivery 通道投递）
-- =====================================================================

-- 提醒计划：某账号对某类业务（或某纪念日）的提醒开关
CREATE TABLE `biz_reminder_plan` (
  `id` BIGINT NOT NULL COMMENT '主键 ID',
  `account_id` BIGINT NOT NULL COMMENT '所属账号 ID',
  `business_type` TINYINT NOT NULL COMMENT '业务类型：1=DIARY_DAILY 2=MEMORIAL_DAY',
  `target_id` BIGINT NOT NULL DEFAULT 0 COMMENT '目标业务 ID（0=该类业务全局计划；纪念日提醒填纪念日 ID）',
  `enabled` TINYINT(1) NOT NULL DEFAULT 1 COMMENT '是否启用：0-关 1-开',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `created_by` BIGINT NOT NULL DEFAULT 0 COMMENT '创建人账号 ID，系统任务写 0',
  `updated_by` BIGINT NOT NULL DEFAULT 0 COMMENT '更新人账号 ID，系统任务写 0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_reminder_plan` (`account_id`, `business_type`, `target_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='提醒计划表';

-- 站内信：提醒的业务实体（H5 消息中心直接消费；通道投递只是它的副本分发）
CREATE TABLE `biz_notification` (
  `id` BIGINT NOT NULL COMMENT '通知 ID',
  `account_id` BIGINT NOT NULL COMMENT '所属账号 ID',
  `business_type` TINYINT NOT NULL COMMENT '业务类型：1=DIARY_DAILY 2=MEMORIAL_DAY',
  `business_date` DATE NOT NULL COMMENT '业务日期（业务时区口径）',
  `target_id` BIGINT NOT NULL DEFAULT 0 COMMENT '目标业务 ID（0=无关联实体）',
  `title` VARCHAR(128) NOT NULL COMMENT '通知标题',
  `content` VARCHAR(500) DEFAULT NULL COMMENT '通知内容',
  `read_flag` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否已读：0-未读 1-已读',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `created_by` BIGINT NOT NULL DEFAULT 0 COMMENT '创建人账号 ID，系统任务写 0',
  `updated_by` BIGINT NOT NULL DEFAULT 0 COMMENT '更新人账号 ID，系统任务写 0',
  PRIMARY KEY (`id`),
  KEY `idx_notification_account_created` (`account_id`, `created_at`),
  KEY `idx_notification_account_read` (`account_id`, `read_flag`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='站内通知表';

-- 通道投递：一条通知 × 一种通道 = 一行（发送日志由本表承担，替代旧 biz_reminder_log）
CREATE TABLE `biz_notification_delivery` (
  `id` BIGINT NOT NULL COMMENT '主键 ID',
  `notification_id` BIGINT NOT NULL COMMENT '通知 ID',
  `channel` TINYINT NOT NULL COMMENT '发送通道：1=INBOX 2=EMAIL 3=APP_PUSH',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '投递状态：1=PENDING 2=SUCCESS 3=FAILED',
  `attempt_count` INT NOT NULL DEFAULT 0 COMMENT '尝试次数',
  `last_error` VARCHAR(255) DEFAULT NULL COMMENT '最近一次失败原因',
  `sent_at` DATETIME DEFAULT NULL COMMENT '成功投递时间',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `created_by` BIGINT NOT NULL DEFAULT 0 COMMENT '创建人账号 ID，系统任务写 0',
  `updated_by` BIGINT NOT NULL DEFAULT 0 COMMENT '更新人账号 ID，系统任务写 0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_delivery_notification_channel` (`notification_id`, `channel`),
  KEY `idx_delivery_status` (`status`, `id`),
  CONSTRAINT `fk_delivery_notification` FOREIGN KEY (`notification_id`) REFERENCES `biz_notification` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='通知通道投递表';


-- =====================================================================
-- 八、AI
-- =====================================================================

CREATE TABLE `biz_ai_call_log` (
  `id` BIGINT NOT NULL COMMENT '日志 ID',
  `account_id` BIGINT DEFAULT NULL COMMENT '所属账号 ID（匿名调用为空）',
  `scene` VARCHAR(32) NOT NULL COMMENT '调用场景：CHAT / CHAT_STREAM',
  `provider` VARCHAR(32) DEFAULT NULL COMMENT '模型提供方（外部动态名，字符串存储）',
  `model` VARCHAR(64) DEFAULT NULL COMMENT '模型名称',
  `conversation_id` VARCHAR(64) DEFAULT NULL COMMENT '会话 ID',
  `success_flag` TINYINT(1) NOT NULL DEFAULT 1 COMMENT '是否成功：0-失败 1-成功',
  `duration_ms` BIGINT DEFAULT NULL COMMENT '调用耗时，单位毫秒',
  `error_message` VARCHAR(500) DEFAULT NULL COMMENT '失败原因',
  `called_at` DATETIME DEFAULT NULL COMMENT '调用时间',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `created_by` BIGINT NOT NULL DEFAULT 0 COMMENT '创建人账号 ID，系统任务写 0',
  `updated_by` BIGINT NOT NULL DEFAULT 0 COMMENT '更新人账号 ID，系统任务写 0',
  PRIMARY KEY (`id`),
  KEY `idx_ai_call_log_account_called` (`account_id`, `called_at`),
  KEY `idx_ai_call_log_scene_called` (`scene`, `called_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='AI 调用日志表';

CREATE TABLE `biz_ai_provider` (
    `id`                  BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `name`                VARCHAR(64)  NOT NULL COMMENT '展示名，唯一',
    `protocol`            VARCHAR(32)  NOT NULL DEFAULT 'openai-compatible' COMMENT '协议：openai-compatible（预留 anthropic / ollama）',
    `base_url`            VARCHAR(512) NOT NULL COMMENT '网关地址（完整前缀，含 /v1 等路径段）',
    `api_key_cipher`      VARCHAR(2048) NOT NULL COMMENT 'API Key AES-256-GCM 密文',
    `key_hint`            VARCHAR(16)  NULL COMMENT '明文尾 4 位展示 hint',
    `chat_model`          VARCHAR(128) NULL COMMENT '默认聊天模型',
    `embedding_model`     VARCHAR(128) NULL COMMENT '默认向量模型；NULL 表示不支持 RAG',
    `embedding_dimensions` INT          NULL COMMENT '向量维度；NULL 用模型默认',
    `models_json`         JSON         NULL COMMENT '可用模型列表 [{id,name,contextWindow,maxTokens}]',
    `headers_json`        JSON         NULL COMMENT '自定义请求头 {"X-Title":"..."}',
    `enabled`             TINYINT      NOT NULL DEFAULT 1 COMMENT '启用开关：1 启用 / 0 停用',
    `is_default`          TINYINT      NOT NULL DEFAULT 0 COMMENT '是否系统默认供应商：1 是（全局唯一，service 层保证）',
    `created_at`          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `created_by`          BIGINT       NOT NULL DEFAULT 0 COMMENT '创建人用户 ID，系统任务写 0',
    `updated_by`          BIGINT       NOT NULL DEFAULT 0 COMMENT '更新人用户 ID，系统任务写 0',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_ai_provider_name` (`name`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT 'AI 系统级模型供应商';

CREATE TABLE `biz_ai_user_provider` (
    `id`                  BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `user_id`             BIGINT       NOT NULL COMMENT '所属用户（sys_account.id）',
    `name`                VARCHAR(64)  NOT NULL COMMENT '展示名，同用户内唯一',
    `protocol`            VARCHAR(32)  NOT NULL DEFAULT 'openai-compatible' COMMENT '协议：openai-compatible（预留 anthropic / ollama）',
    `base_url`            VARCHAR(512) NOT NULL COMMENT '网关地址（完整前缀，含 /v1 等路径段）',
    `api_key_cipher`      VARCHAR(2048) NOT NULL COMMENT 'API Key AES-256-GCM 密文',
    `key_hint`            VARCHAR(16)  NULL COMMENT '明文尾 4 位展示 hint',
    `chat_model`          VARCHAR(128) NULL COMMENT '默认聊天模型',
    `embedding_model`     VARCHAR(128) NULL COMMENT '默认向量模型；NULL 表示不支持 RAG',
    `embedding_dimensions` INT          NULL COMMENT '向量维度；NULL 用模型默认',
    `models_json`         JSON         NULL COMMENT '可用模型列表 [{id,name,contextWindow,maxTokens}]',
    `headers_json`        JSON         NULL COMMENT '自定义请求头 {"X-Title":"..."}',
    `is_default`          TINYINT      NOT NULL DEFAULT 0 COMMENT '是否默认绑定：1 是（同用户唯一，service 层保证）',
    `created_at`          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `created_by`          BIGINT       NOT NULL DEFAULT 0 COMMENT '创建人用户 ID',
    `updated_by`          BIGINT       NOT NULL DEFAULT 0 COMMENT '更新人用户 ID',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_ai_user_provider_user_name` (`user_id`, `name`),
    KEY `idx_ai_user_provider_user` (`user_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT 'AI 用户级模型供应商绑定';

-- =====================================================================
-- 九、知识库（RAG）
-- =====================================================================

CREATE TABLE `biz_knowledge_base` (
  `id` BIGINT NOT NULL COMMENT '知识库 ID',
  `account_id` BIGINT DEFAULT NULL COMMENT '所属账号 ID，公共知识库可为空',
  `name` VARCHAR(128) NOT NULL COMMENT '知识库名称',
  `code` VARCHAR(64) NOT NULL COMMENT '知识库唯一编码',
  `description` VARCHAR(255) DEFAULT NULL COMMENT '知识库描述',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态：1=ENABLED 0=DISABLED',
  `visibility` TINYINT NOT NULL DEFAULT 1 COMMENT '可见范围：1=PRIVATE 2=PUBLIC',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `created_by` BIGINT NOT NULL DEFAULT 0 COMMENT '创建人账号 ID，系统任务写 0',
  `updated_by` BIGINT NOT NULL DEFAULT 0 COMMENT '更新人账号 ID，系统任务写 0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_knowledge_base_code` (`code`),
  KEY `idx_knowledge_base_account_status` (`account_id`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='知识库表';

CREATE TABLE `biz_knowledge_document` (
  `id` BIGINT NOT NULL COMMENT '文档 ID',
  `knowledge_base_id` BIGINT NOT NULL COMMENT '所属知识库 ID',
  `account_id` BIGINT DEFAULT NULL COMMENT '上传账号 ID',
  `title` VARCHAR(255) NOT NULL COMMENT '文档标题',
  `source_type` TINYINT NOT NULL COMMENT '来源类型：1=UPLOAD 2=URL 3=MANUAL',
  `file_name` VARCHAR(255) DEFAULT NULL COMMENT '原始文件名',
  `file_path` VARCHAR(512) DEFAULT NULL COMMENT '原始文件路径或对象存储地址',
  `mime_type` VARCHAR(128) DEFAULT NULL COMMENT '文件类型',
  `content_hash` VARCHAR(64) DEFAULT NULL COMMENT '文档内容哈希',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态：1=PENDING 2=PARSING 3=VECTORIZED 4=FAILED',
  `chunk_count` INT NOT NULL DEFAULT 0 COMMENT '切片数量',
  `last_error` VARCHAR(500) DEFAULT NULL COMMENT '最后一次失败原因',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `created_by` BIGINT NOT NULL DEFAULT 0 COMMENT '创建人账号 ID，系统任务写 0',
  `updated_by` BIGINT NOT NULL DEFAULT 0 COMMENT '更新人账号 ID，系统任务写 0',
  PRIMARY KEY (`id`),
  KEY `idx_knowledge_document_kb_status` (`knowledge_base_id`, `status`),
  KEY `idx_knowledge_document_account_created` (`account_id`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='知识库文档表';

CREATE TABLE `biz_knowledge_chunk_task` (
  `id` BIGINT NOT NULL COMMENT '任务 ID',
  `knowledge_base_id` BIGINT NOT NULL COMMENT '知识库 ID',
  `document_id` BIGINT NOT NULL COMMENT '文档 ID',
  `task_type` TINYINT NOT NULL COMMENT '任务类型：1=PARSE 2=EMBED 3=REINDEX 4=DELETE_VECTOR',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态：1=PENDING 2=RUNNING 3=SUCCESS 4=FAILED',
  `retry_count` INT NOT NULL DEFAULT 0 COMMENT '重试次数',
  `last_error` VARCHAR(500) DEFAULT NULL COMMENT '最后一次失败原因',
  `started_at` DATETIME DEFAULT NULL COMMENT '开始时间',
  `finished_at` DATETIME DEFAULT NULL COMMENT '结束时间',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `created_by` BIGINT NOT NULL DEFAULT 0 COMMENT '创建人账号 ID，系统任务写 0',
  `updated_by` BIGINT NOT NULL DEFAULT 0 COMMENT '更新人账号 ID，系统任务写 0',
  PRIMARY KEY (`id`),
  KEY `idx_knowledge_chunk_task_document_status` (`document_id`, `status`),
  KEY `idx_knowledge_chunk_task_kb_type` (`knowledge_base_id`, `task_type`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='知识库切片与向量任务表';

-- 全库唯一 AUTO_INCREMENT 表（切片量大，采用自增主键）
CREATE TABLE `biz_knowledge_chunk` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
  `document_id` BIGINT NOT NULL COMMENT '所属文档 ID',
  `knowledge_base_id` BIGINT NOT NULL COMMENT '所属知识库 ID',
  `chunk_index` INT NOT NULL DEFAULT 0 COMMENT '切片序号，从 0 开始',
  `content` TEXT NOT NULL COMMENT '切片文本内容',
  `content_length` INT DEFAULT 0 COMMENT '字符数',
  `vector_id` VARCHAR(64) DEFAULT NULL COMMENT 'Milvus 向量主键 ID，用于删除/重建',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态：1=PENDING 2=VECTORIZED 3=FAILED',
  `last_error` VARCHAR(1000) DEFAULT NULL COMMENT '向量化失败时的错误信息',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `created_by` BIGINT NOT NULL DEFAULT 0 COMMENT '创建人账号 ID',
  `updated_by` BIGINT NOT NULL DEFAULT 0 COMMENT '更新人账号 ID',
  PRIMARY KEY (`id`),
  KEY `idx_knowledge_chunk_doc` (`document_id`, `chunk_index`),
  KEY `idx_knowledge_chunk_kb_status` (`knowledge_base_id`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='知识库文档切片表';

-- =====================================================================
-- 十、勋章
-- =====================================================================

CREATE TABLE `biz_achievement_medal` (
  `id` BIGINT NOT NULL COMMENT '勋章 ID',
  `code` VARCHAR(64) NOT NULL COMMENT '勋章唯一编码',
  `name` VARCHAR(64) NOT NULL COMMENT '勋章名称',
  `description` VARCHAR(255) NOT NULL COMMENT '解锁条件描述',
  `icon` VARCHAR(8) NOT NULL COMMENT '勋章图标 Emoji',
  `category` TINYINT NOT NULL COMMENT '分类：1=STREAK 2=TOTAL 3=TIME 4=SPECIAL',
  `difficulty` INT NOT NULL DEFAULT 1 COMMENT '难度等级 1-6',
  `condition_value` INT NOT NULL DEFAULT 0 COMMENT '解锁阈值',
  `sort_order` INT NOT NULL DEFAULT 0 COMMENT '排序值',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_medal_code` (`code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='勋章定义表';

CREATE TABLE `biz_user_medal` (
  `id` BIGINT NOT NULL COMMENT '记录 ID',
  `account_id` BIGINT NOT NULL COMMENT '账号 ID',
  `medal_id` BIGINT NOT NULL COMMENT '勋章 ID',
  `unlocked_at` DATETIME NOT NULL COMMENT '解锁时间',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_medal` (`account_id`, `medal_id`),
  KEY `idx_user_medal_account` (`account_id`, `unlocked_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='账号勋章解锁记录';

-- =====================================================================
-- 种子数据
-- =====================================================================

-- 打卡系统预设标签 20 个
INSERT INTO `biz_checkin_tag` (`id`, `account_id`, `name`, `icon`, `is_system`) VALUES
(1, NULL, '运动出汗', '💪', 1),
(2, NULL, '跑步', '🏃', 1),
(3, NULL, '健身', '🏋️', 1),
(4, NULL, '瑜伽', '🧘', 1),
(5, NULL, '早起成功', '🌅', 1),
(6, NULL, '晨型人', '☀️', 1),
(7, NULL, '健康饮食', '🥗', 1),
(8, NULL, '没喝奶茶', '🧋', 1),
(9, NULL, '自己做饭', '🍳', 1),
(10, NULL, '多喝水', '💧', 1),
(11, NULL, '读书', '📖', 1),
(12, NULL, '背单词', '📝', 1),
(13, NULL, '练琴', '🎹', 1),
(14, NULL, '学习打卡', '📚', 1),
(15, NULL, '早睡成功', '🌙', 1),
(16, NULL, '充足睡眠', '😴', 1),
(17, NULL, '整理房间', '🧹', 1),
(18, NULL, '冥想', '🧠', 1),
(19, NULL, '不刷手机', '📵', 1),
(20, NULL, '断舍离', '✨', 1);

-- 勋章定义 12 个
INSERT INTO `biz_achievement_medal` (`id`, `code`, `name`, `description`, `icon`, `category`, `difficulty`, `condition_value`, `sort_order`) VALUES
(1, 'streak_3', '初心者', '连续打卡 3 天', '🔥', 1, 1, 3, 1),
(2, 'streak_7', '小坚持', '连续打卡 7 天', '🔥', 1, 2, 7, 2),
(3, 'streak_21', '习惯养成', '连续打卡 21 天', '🔥', 1, 3, 21, 3),
(4, 'streak_30', '自律达人', '连续打卡 30 天', '🔥', 1, 4, 30, 4),
(5, 'streak_100', '钢铁意志', '连续打卡 100 天', '🔥', 1, 5, 100, 5),
(6, 'total_100', '百次打卡', '累计打卡 100 次', '📊', 2, 3, 100, 6),
(7, 'total_1000', '千次打卡', '累计打卡 1000 次', '📊', 2, 5, 1000, 7),
(8, 'early_bird_7', '早起鸟', '6:00 前打卡累计 7 次', '⏰', 3, 3, 7, 8),
(9, 'night_owl_7', '夜猫子', '23:00 后打卡累计 7 次', '⏰', 3, 2, 7, 9),
(10, 'all_done_day', '全勤日', '一天内完成所有任务', '⭐', 4, 2, 1, 10),
(11, 'multi_task_5', '多面手', '同时拥有 5 个以上任务', '⭐', 4, 2, 5, 11),
(12, 'comeback', '回归者', '断签后重新连续 7 天', '⭐', 4, 3, 7, 12);

-- =====================================================================
-- 六、文章（博客）
-- 存量库补结构/补种走 docs/ops/article-module.sql（幂等，勿 DROP）。
-- =====================================================================

CREATE TABLE `biz_article` (
  `id` BIGINT NOT NULL COMMENT '文章 ID',
  `account_id` BIGINT NOT NULL COMMENT '作者账号 ID（后台发布账号）',
  `category_id` BIGINT DEFAULT NULL COMMENT '分类 ID（biz_article_category.id）',
  `title` VARCHAR(255) NOT NULL COMMENT '标题',
  `summary` VARCHAR(512) DEFAULT NULL COMMENT '摘要（列表/SEO description）',
  `content` LONGTEXT NOT NULL COMMENT '正文（富文本 HTML）',
  `content_text` MEDIUMTEXT DEFAULT NULL COMMENT '正文纯文本（搜索/字数/摘要兜底）',
  `cover_path` VARCHAR(512) DEFAULT NULL COMMENT '封面图路径',
  `visibility` TINYINT NOT NULL DEFAULT 2 COMMENT '可见范围：1=PRIVATE 2=PUBLIC',
  `published` TINYINT NOT NULL DEFAULT 0 COMMENT '发布状态：0=未发布 1=已发布',
  `published_at` DATETIME DEFAULT NULL COMMENT '发布时间',
  `allow_comment` TINYINT NOT NULL DEFAULT 1 COMMENT '是否允许评论：1=是 0=否',
  `pinned` TINYINT NOT NULL DEFAULT 0 COMMENT '是否置顶：1=是 0=否',
  `pinned_at` DATETIME DEFAULT NULL COMMENT '置顶时间',
  `source_type` TINYINT NOT NULL DEFAULT 1 COMMENT '来源：1=原创 2=转载',
  `is_ai_generated` TINYINT NOT NULL DEFAULT 0 COMMENT '是否 AI 辅助生成：1=是 0=否',
  `word_count` INT NOT NULL DEFAULT 0 COMMENT '正文字数',
  `read_duration` INT NOT NULL DEFAULT 0 COMMENT '预计阅读时长（分钟）',
  `view_count` INT NOT NULL DEFAULT 0 COMMENT '浏览量（简单 +1）',
  `like_count` INT NOT NULL DEFAULT 0 COMMENT '点赞数',
  `comment_count` INT NOT NULL DEFAULT 0 COMMENT '评论数',
  `share_count` INT NOT NULL DEFAULT 0 COMMENT '分享次数',
  `hot_score` INT NOT NULL DEFAULT 0 COMMENT '热度分（view*1+like*3+comment*5+share*2）',
  `deleted_at` DATETIME DEFAULT NULL COMMENT '软删除时间',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `created_by` BIGINT NOT NULL DEFAULT 0 COMMENT '创建人账号 ID',
  `updated_by` BIGINT NOT NULL DEFAULT 0 COMMENT '更新人账号 ID',
  PRIMARY KEY (`id`),
  KEY `idx_article_publish` (`published`, `published_at`),
  KEY `idx_article_category` (`category_id`),
  KEY `idx_article_pinned` (`pinned`, `published_at`),
  KEY `idx_article_author` (`account_id`),
  KEY `idx_article_hot` (`published`, `hot_score`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='文章表';

CREATE TABLE `biz_article_category` (
  `id` BIGINT NOT NULL COMMENT '分类 ID',
  `parent_id` BIGINT DEFAULT NULL COMMENT '父分类 ID，顶级为空',
  `name` VARCHAR(64) NOT NULL COMMENT '分类名',
  `slug` VARCHAR(64) DEFAULT NULL COMMENT 'URL 标识（小写字母数字连字符，唯一）',
  `description` VARCHAR(255) DEFAULT NULL COMMENT '描述',
  `icon_path` VARCHAR(512) DEFAULT NULL COMMENT '图标路径',
  `cover_path` VARCHAR(512) DEFAULT NULL COMMENT '分类封面路径',
  `sort_order` INT NOT NULL DEFAULT 0 COMMENT '排序值（小在前）',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态：1=启用 0=停用',
  `article_count` INT NOT NULL DEFAULT 0 COMMENT '已发布文章数（冗余，增量维护）',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `created_by` BIGINT NOT NULL DEFAULT 0,
  `updated_by` BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_article_category_slug` (`slug`),
  KEY `idx_article_category_parent` (`parent_id`),
  KEY `idx_article_category_sort` (`status`, `sort_order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='文章分类表';

CREATE TABLE `biz_article_tag_rel` (
  `id` BIGINT NOT NULL COMMENT '主键 ID',
  `article_id` BIGINT NOT NULL COMMENT '文章 ID',
  `tag_id` BIGINT NOT NULL COMMENT '标签 ID（biz_user_tag.id）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_article_tag_rel` (`article_id`, `tag_id`),
  KEY `idx_article_tag_rel_tag` (`tag_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='文章与标签关联表';

CREATE TABLE `biz_comment` (
  `id` BIGINT NOT NULL COMMENT '评论 ID',
  `target_type` TINYINT NOT NULL COMMENT '目标类型：1=DIARY 2=ARTICLE',
  `target_id` BIGINT NOT NULL COMMENT '目标 ID',
  `account_id` BIGINT NOT NULL COMMENT '评论账号 ID',
  `parent_id` BIGINT DEFAULT NULL COMMENT '直接父评论 ID，顶级为空',
  `root_id` BIGINT DEFAULT NULL COMMENT '楼层根评论 ID，顶级为空',
  `reply_account_id` BIGINT DEFAULT NULL COMMENT '被回复账号 ID（展示 @某人）',
  `content` TEXT NOT NULL COMMENT '评论内容',
  `content_type` TINYINT NOT NULL DEFAULT 1 COMMENT '内容类型：1=TEXT 2=RICH_TEXT',
  `like_count` INT NOT NULL DEFAULT 0 COMMENT '评论点赞数（预留）',
  `ip` VARCHAR(64) DEFAULT NULL COMMENT '发布 IP',
  `location_name` VARCHAR(128) DEFAULT NULL COMMENT '发布地点（逆地理地名）',
  `platform` TINYINT DEFAULT NULL COMMENT '发布平台：1=WEB 2=ADMIN 3=ANDROID',
  `device` VARCHAR(128) DEFAULT NULL COMMENT '发布设备/UA 摘要',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态：1=正常 0=隐藏',
  `deleted_at` DATETIME DEFAULT NULL COMMENT '软删除时间',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '评论时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `created_by` BIGINT NOT NULL DEFAULT 0,
  `updated_by` BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  KEY `idx_comment_target` (`target_type`, `target_id`, `created_at`),
  KEY `idx_comment_root` (`root_id`),
  KEY `idx_comment_account` (`account_id`),
  KEY `idx_comment_status` (`target_type`, `target_id`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='通用评论表（日记/文章共用）';

CREATE TABLE `biz_like` (
  `id` BIGINT NOT NULL COMMENT '主键 ID',
  `target_type` TINYINT NOT NULL COMMENT '目标类型：1=DIARY 2=ARTICLE',
  `target_id` BIGINT NOT NULL COMMENT '目标 ID',
  `account_id` BIGINT NOT NULL COMMENT '点赞账号 ID',
  `ip` VARCHAR(64) DEFAULT NULL COMMENT '点赞 IP',
  `platform` TINYINT DEFAULT NULL COMMENT '点赞平台：1=WEB 2=ADMIN 3=ANDROID',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '点赞时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_like_target_account` (`target_type`, `target_id`, `account_id`),
  KEY `idx_like_account` (`account_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='通用点赞表（日记/文章共用）';

-- 文章菜单（存量库走 docs/ops/article-module.sql，新库在此全量种子）
INSERT INTO `sys_menu` (`id`, `parent_id`, `name`, `path`, `component`, `redirect`, `meta`, `menu_type`, `status`) VALUES
(33, NULL, 'ArticleDir', '/article', NULL, '/article/list', '{"title":"文章管理","icon":"ep:document","rank":13,"showLink":true}', 1, 1),
(43, 33, 'ArticleList', '/article/list', 'business/article/index', NULL, '{"title":"文章列表","rank":1,"showLink":true,"showParent":true}', 2, 1),
(47, 33, 'ArticleCategory', '/article/category', 'business/article-category/index', NULL, '{"title":"文章分类","rank":2,"showLink":true,"showParent":true}', 2, 1),
(64, 60, 'CommentManage', '/ops/comment', 'business/comment/index', NULL, '{"title":"评论管理","rank":4,"showLink":true,"showParent":true}', 2, 1);

-- 默认文章分类
INSERT INTO `biz_article_category` (`id`, `parent_id`, `name`, `slug`, `description`, `sort_order`, `status`, `created_by`, `updated_by`) VALUES
(1001, NULL, '随笔', 'essay', '生活随想、日常记录', 1, 1, 0, 0),
(1002, NULL, '技术', 'tech', '技术分享与总结', 2, 1, 0, 0),
(1003, NULL, '生活', 'life', '旅行、美食、生活方式', 3, 1, 0, 0);


SET FOREIGN_KEY_CHECKS = 1;
