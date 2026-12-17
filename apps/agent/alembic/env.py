"""Alembic 迁移环境（AI 域表）。

agent 拥有的表：ai_* 与 knowledge_*（与 Java Flyway 移交后保持同一批表）。
Java 业务表不在迁移范围；本 env 只做元数据版本管理，不反向改业务表。
"""

from __future__ import annotations

from logging.config import fileConfig

from sqlalchemy import engine_from_config, pool

from alembic import context
from app.core.config import settings

config = context.config

if config.config_file_name is not None:
    fileConfig(config.config_file_name)

# AI 域表的元数据在这里汇总（第 2-4 步逐步补充）：
#   from app.models.ai import *  # noqa: F401,F403
#   target_metadata = Base.metadata
target_metadata = None


def _db_url() -> str:
    # alembic.ini 里不放密码，运行时用环境变量拼 URL
    url = config.get_main_option("sqlalchemy.url")
    return url or settings.sqlalchemy_url


def run_migrations_offline() -> None:
    context.configure(
        url=_db_url(),
        target_metadata=target_metadata,
        literal_binds=True,
        dialect_opts={"paramstyle": "named"},
    )
    with context.begin_transaction():
        context.run_migrations()


def run_migrations_online() -> None:
    cfg = config.get_section(config.config_ini_section) or {}
    cfg["sqlalchemy.url"] = _db_url()
    connectable = engine_from_config(
        cfg,
        prefix="sqlalchemy.",
        poolclass=pool.NullPool,
    )
    with connectable.connect() as connection:
        context.configure(connection=connection, target_metadata=target_metadata)
        with context.begin_transaction():
            context.run_migrations()


if context.is_offline_mode():
    run_migrations_offline()
else:
    run_migrations_online()
