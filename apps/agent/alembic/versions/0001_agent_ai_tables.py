"""agent 拥有的 AI 域 + 知识库基线表

这些表历史上由 Java 侧 Flyway V1/V2/V3 创建，域分割后移交 Python（agent）持有。
本迁移使用 CREATE TABLE IF NOT EXISTS，幂等：
- 老库（已有 Flyway 建表）：语句被 MySQL 忽略，仅登记 alembic 版本，不动数据。
- 新库（仅跑 agent alembic）：直接建出全部 AI 域表。
Flyway 侧保留原历史脚本不动（避免老库校验和/缺失脚本告警）。
列定义与 Flyway 终态一致（biz_ai_call_log.scene 为 V2 后的 VARCHAR）。

Revision ID: 0001_agent_ai_tables
Revises:
Create Date: 2026-11-25
"""

from __future__ import annotations

import sqlalchemy as sa

from alembic import op

revision = "0001_agent_ai_tables"
down_revision = None
branch_labels = None
depends_on = None

# 与 Flyway V1/V2/V3 终态逐字对齐；IF NOT EXISTS 保证幂等
_TABLES: tuple[str, ...] = (
    """
    CREATE TABLE IF NOT EXISTS `biz_ai_provider` (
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
    ) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT 'AI 系统级模型供应商'
    """,
    """
    CREATE TABLE IF NOT EXISTS `biz_ai_user_provider` (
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
    ) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT 'AI 用户级模型供应商绑定'
    """,
    """
    CREATE TABLE IF NOT EXISTS `biz_ai_call_log` (
        `id` BIGINT NOT NULL COMMENT '日志 ID',
        `account_id` BIGINT DEFAULT NULL COMMENT '所属账号 ID（匿名调用为空）',
        `scene` VARCHAR(32) NOT NULL COMMENT '调用场景：CHAT / CHAT_STREAM / BILL_ANALYSIS',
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
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='AI 调用日志表'
    """,
    """
    CREATE TABLE IF NOT EXISTS `biz_ai_bill_analysis_record` (
        `id` BIGINT NOT NULL COMMENT '分析记录 ID',
        `account_id` BIGINT NOT NULL COMMENT '所属账号 ID',
        `book_id` BIGINT DEFAULT NULL COMMENT '账本 ID',
        `book_name` VARCHAR(64) DEFAULT NULL COMMENT '账本名称',
        `start_date` DATE NOT NULL COMMENT '分析开始日期',
        `end_date` DATE NOT NULL COMMENT '分析结束日期',
        `entry_count` INT NOT NULL DEFAULT 0 COMMENT '分析账单条数',
        `question` VARCHAR(255) DEFAULT NULL COMMENT '补充分析问题',
        `summary` VARCHAR(1000) DEFAULT NULL COMMENT '分析摘要',
        `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
        `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
        `created_by` BIGINT NOT NULL DEFAULT 0 COMMENT '创建人账号 ID，系统任务写 0',
        `updated_by` BIGINT NOT NULL DEFAULT 0 COMMENT '更新人账号 ID，系统任务写 0',
        PRIMARY KEY (`id`),
        KEY `idx_ai_bill_analysis_account_created` (`account_id`, `created_at`),
        KEY `idx_ai_bill_analysis_account_range` (`account_id`, `start_date`, `end_date`)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='AI 账单分析历史表'
    """,
    """
    CREATE TABLE IF NOT EXISTS `biz_knowledge_base` (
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
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='知识库表'
    """,
    """
    CREATE TABLE IF NOT EXISTS `biz_knowledge_document` (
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
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='知识库文档表'
    """,
    """
    CREATE TABLE IF NOT EXISTS `biz_knowledge_chunk_task` (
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
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='知识库切片与向量任务表'
    """,
    """
    CREATE TABLE IF NOT EXISTS `biz_knowledge_chunk` (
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
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='知识库文档切片表'
    """,
)


def upgrade() -> None:
    bind = op.get_bind()
    for ddl in _TABLES:
        bind.execute(sa.text(" ".join(ddl.split())))


def downgrade() -> None:
    bind = op.get_bind()
    for table in (
        "biz_knowledge_chunk",
        "biz_knowledge_chunk_task",
        "biz_knowledge_document",
        "biz_knowledge_base",
        "biz_ai_bill_analysis_record",
        "biz_ai_call_log",
        "biz_ai_user_provider",
        "biz_ai_provider",
    ):
        bind.execute(sa.text(f"DROP TABLE IF EXISTS `{table}`"))
