"""对齐 V1__baseline.sql：补 biz_ai_provider.is_default、修正 call_log.scene 注释

Revision ID: 0004_align_baseline
Revises: 0003_vision_model
Create Date: 2026-12-14

0001 用的是 CREATE TABLE IF NOT EXISTS，因此「只在 0001 里修正列定义」对已经迁移过的库无效，
必须由本迁移补差值（信息模式先查后改，可重复执行）。

差异来源：0001 早期版本漏抄了 V1 基线里 biz_ai_provider 的 is_default 列，导致仅走 alembic
建出的库里 `SELECT ... ORDER BY is_default DESC` 直接报 1054，供应商路由与聊天全线不可用。
"""

from __future__ import annotations

from sqlalchemy import text

from alembic import op

revision = "0004_align_baseline"
down_revision = "0003_vision_model"
branch_labels = None
depends_on = None

_SCENE_COMMENT = "调用场景：CHAT / CHAT_STREAM"


def _column_exists(conn: object, table: str, column: str) -> bool:
    row = conn.execute(  # type: ignore[attr-defined]
        text(
            "SELECT COUNT(*) FROM information_schema.COLUMNS "
            "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = :table AND COLUMN_NAME = :column"
        ),
        {"table": table, "column": column},
    ).scalar_one()
    return int(row) > 0


def _column_comment(conn: object, table: str, column: str) -> str | None:
    return conn.execute(  # type: ignore[attr-defined]
        text(
            "SELECT COLUMN_COMMENT FROM information_schema.COLUMNS "
            "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = :table AND COLUMN_NAME = :column"
        ),
        {"table": table, "column": column},
    ).scalar()


def upgrade() -> None:
    conn = op.get_bind()

    if not _column_exists(conn, "biz_ai_provider", "is_default"):
        op.execute(
            "ALTER TABLE `biz_ai_provider` "
            "ADD COLUMN `is_default` TINYINT NOT NULL DEFAULT 0 "
            "COMMENT '是否系统默认供应商：1 是（全局唯一，service 层保证）' AFTER `enabled`"
        )

    if _column_comment(conn, "biz_ai_call_log", "scene") != _SCENE_COMMENT:
        op.execute(
            "ALTER TABLE `biz_ai_call_log` "
            f"MODIFY COLUMN `scene` VARCHAR(32) NOT NULL COMMENT '{_SCENE_COMMENT}'"
        )


def downgrade() -> None:
    # 不回滚：is_default 是基线既有列，scene 注释为纯元数据；
    # 生产库严禁 DROP，两者都不该被撤掉。
    pass
