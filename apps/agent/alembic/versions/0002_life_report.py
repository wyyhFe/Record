"""生活周报/月报历史表（agent 域）。

Revision ID: 0002_life_report
Revises: 0001_agent_ai_tables
Create Date: 2026-12-09

biz_ai_life_report：每次生成的完整报告快照（result_json），
列表页只读 title/summary，详情页还原 result_json。
"""

from __future__ import annotations

from alembic import op

revision = "0002_life_report"
down_revision = "0001_agent_ai_tables"
branch_labels = None
depends_on = None


def upgrade() -> None:
    # IF NOT EXISTS：老库若已手工建过表也不报错（与 0001 的幂等策略一致）
    op.execute(
        """
        CREATE TABLE IF NOT EXISTS `biz_ai_life_report` (
            `id`          BIGINT       NOT NULL COMMENT '主键（雪花 ID，对齐 Java ASSIGN_ID）',
            `account_id`  BIGINT       NOT NULL COMMENT '账号 ID',
            `period`      VARCHAR(16)  NOT NULL COMMENT '周期：week / month / custom',
            `start_date`  DATE         NOT NULL COMMENT '统计起始日（含）',
            `end_date`    DATE         NOT NULL COMMENT '统计结束日（含）',
            `title`       VARCHAR(255) NOT NULL COMMENT '报告标题',
            `summary`     VARCHAR(500) NULL COMMENT '摘要（列表展示）',
            `result_json` JSON         NULL COMMENT '完整报告快照（LifeReportResponse）',
            `created_at`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
            PRIMARY KEY (`id`),
            KEY `idx_life_report_account_created` (`account_id`, `created_at`)
        ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='生活周报/月报历史'
        """
    )


def downgrade() -> None:
    op.execute("DROP TABLE IF EXISTS `biz_ai_life_report`")
