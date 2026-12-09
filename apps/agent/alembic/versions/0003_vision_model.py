"""供应商增加视觉模型字段（拍照 OCR 用）。

Revision ID: 0003_vision_model
Revises: 0002_life_report
Create Date: 2026-12-09

biz_ai_provider / biz_ai_user_provider 各加 vision_model：
- 与 chat_model 并列，留空表示该供应商不能看图（OCR 接口会返回可读错误）。
- MySQL 8 的 ADD COLUMN 不支持 IF NOT EXISTS，这里先查 information_schema 再决定是否执行。
"""

from __future__ import annotations

from sqlalchemy import text

from alembic import op

revision = "0003_vision_model"
down_revision = "0002_life_report"
branch_labels = None
depends_on = None

_TABLES = ("biz_ai_provider", "biz_ai_user_provider")


def _column_exists(conn: object, table: str, column: str) -> bool:
    row = conn.execute(  # type: ignore[attr-defined]
        text(
            "SELECT COUNT(*) FROM information_schema.COLUMNS "
            "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = :table AND COLUMN_NAME = :column"
        ),
        {"table": table, "column": column},
    ).scalar_one()
    return int(row) > 0


def upgrade() -> None:
    conn = op.get_bind()
    for table in _TABLES:
        if not _column_exists(conn, table, "vision_model"):
            op.execute(
                f"ALTER TABLE `{table}` "
                "ADD COLUMN `vision_model` VARCHAR(128) NULL COMMENT '默认视觉模型（拍照识别用）' "
                "AFTER `embedding_model`"
            )


def downgrade() -> None:
    conn = op.get_bind()
    for table in _TABLES:
        if _column_exists(conn, table, "vision_model"):
            op.execute(f"ALTER TABLE `{table}` DROP COLUMN `vision_model`")
