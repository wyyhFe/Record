-- =====================================================================
-- V3: 可插拔模型供应商
-- 背景：原实现把供应商硬编码在 AiProvider 枚举 + application.yaml（app.ai.active
--       切换），用户无法自助接入自己的网关/Key。改为数据库驱动：
--       - biz_ai_provider      系统级（管理员维护、全局共享；本期不暴露管理接口）
--       - biz_ai_user_provider 用户级（用户自建绑定，一用户一默认）
-- API Key 一律 AES-256-GCM 密文入库（主密钥走环境变量 APP_AI_PROVIDER_KEK）。
-- =====================================================================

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
