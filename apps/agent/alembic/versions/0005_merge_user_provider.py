"""合并用户级供应商进 biz_ai_provider，并清理 vision_model。

Revision ID: 0005_merge_user_provider
Revises: 0004_align_baseline
Create Date: 2026-12-14

- biz_ai_provider 加 user_id（0=系统全局，>0=用户自建），唯一键改 (user_id, name)。
- 删除 biz_ai_user_provider（用户级供应商并入同一张表，生产库已确认为空表）。
- 清理已下线的 vision_model 列。
全部操作先查 information_schema，可重复执行。
"""

from __future__ import annotations

from sqlalchemy import text

from alembic import op

revision = "0005_merge_user_provider"
down_revision = "0004_align_baseline"
branch_labels = None
depends_on = None


def _column_exists(conn: object, table: str, column: str) -> bool:
    row = conn.execute(  # type: ignore[attr-defined]
        text(
            "SELECT COUNT(*) FROM information_schema.COLUMNS "
            "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = :table AND COLUMN_NAME = :column"
        ),
        {"table": table, "column": column},
    ).scalar_one()
    return int(row) > 0


def _table_exists(conn: object, table: str) -> bool:
    row = conn.execute(  # type: ignore[attr-defined]
        text(
            "SELECT COUNT(*) FROM information_schema.TABLES "
            "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = :table"
        ),
        {"table": table},
    ).scalar_one()
    return int(row) > 0


def _index_exists(conn: object, table: str, index: str) -> bool:
    row = conn.execute(  # type: ignore[attr-defined]
        text(
            "SELECT COUNT(*) FROM information_schema.STATISTICS "
            "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = :table AND INDEX_NAME = :index"
        ),
        {"table": table, "index": index},
    ).scalar_one()
    return int(row) > 0


def upgrade() -> None:
    conn = op.get_bind()

    if not _column_exists(conn, "biz_ai_provider", "user_id"):
        op.execute(
            "ALTER TABLE `biz_ai_provider` "
            "ADD COLUMN `user_id` BIGINT NOT NULL DEFAULT 0 "
            "COMMENT '所属用户 ID（sys_account.id），0=系统全局' AFTER `id`"
        )

    if _table_exists(conn, "biz_ai_user_provider"):
        op.execute("DROP TABLE `biz_ai_user_provider`")

    if _column_exists(conn, "biz_ai_provider", "vision_model"):
        op.execute("ALTER TABLE `biz_ai_provider` DROP COLUMN `vision_model`")

    if _index_exists(conn, "biz_ai_provider", "uk_ai_provider_name"):
        op.execute("ALTER TABLE `biz_ai_provider` DROP INDEX `uk_ai_provider_name`")

    if not _index_exists(conn, "biz_ai_provider", "uk_ai_provider_user_name"):
        op.execute(
            "ALTER TABLE `biz_ai_provider` "
            "ADD UNIQUE KEY `uk_ai_provider_user_name` (`user_id`, `name`)"
        )

    if not _index_exists(conn, "biz_ai_provider", "idx_ai_provider_user"):
        op.execute("ALTER TABLE `biz_ai_provider` ADD KEY `idx_ai_provider_user` (`user_id`)")


def downgrade() -> None:
    # 不回滚：用户级供应商表已并入 biz_ai_provider，数据合并不存在无损逆向。
    pass
