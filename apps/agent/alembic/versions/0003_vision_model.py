"""供应商视觉模型字段（功能已下线，revision 节点保留）。

Revision ID: 0003_vision_model
Revises: 0002_life_report
Create Date: 2026-12-09

图片识别不做，vision_model 列已从 V1__baseline.sql 移除。
本迁移保留为空操作，避免已执行过的库在 alembic 链上断节；
老库若曾建出该列，由 0005_merge_user_provider 统一清理。
"""

from __future__ import annotations

revision = "0003_vision_model"
down_revision = "0002_life_report"
branch_labels = None
depends_on = None


def upgrade() -> None:
    pass


def downgrade() -> None:
    pass
