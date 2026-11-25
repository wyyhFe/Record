"""知识库域 ORM 模型 —— 映射已部署的 biz_knowledge_* 表。

关键点（与 Java 侧数据字节兼容）：
- 状态/类型列是 TINYINT，存 int code（见 enums.py，对齐 Java D17 枚举）。
  Java 实体历史遗留用 String 字段写这些列，是潜在 bug；Python 侧直接用 int code，
  与真实 schema 一致，且能读写既有行。
- 审计列 created_at/updated_at/created_by/updated_by 由 DB 默认值维护；
  插入时显式给 created_by/updated_by 赋值（Java 用 MetaObjectHandler 自动填充）。
"""

from __future__ import annotations

from datetime import datetime

from sqlalchemy import BigInteger, DateTime, Integer, String, Text
from sqlalchemy.orm import DeclarativeBase, Mapped, mapped_column


class Base(DeclarativeBase):
    pass


class KnowledgeBase(Base):
    __tablename__ = "biz_knowledge_base"

    id: Mapped[int] = mapped_column(BigInteger, primary_key=True)
    account_id: Mapped[int | None] = mapped_column(BigInteger, nullable=True)
    name: Mapped[str] = mapped_column(String(128), nullable=False)
    code: Mapped[str] = mapped_column(String(64), nullable=False, unique=True)
    description: Mapped[str | None] = mapped_column(String(255), nullable=True)
    status: Mapped[int] = mapped_column(Integer, nullable=False, default=1)  # 1=ENABLED 0=DISABLED
    visibility: Mapped[int] = mapped_column(Integer, nullable=False, default=1)  # 1=PRIVATE 2=PUBLIC
    created_at: Mapped[datetime | None] = mapped_column(DateTime, nullable=True)
    updated_at: Mapped[datetime | None] = mapped_column(DateTime, nullable=True)
    created_by: Mapped[int] = mapped_column(BigInteger, nullable=False, default=0)
    updated_by: Mapped[int] = mapped_column(BigInteger, nullable=False, default=0)


class KnowledgeDocument(Base):
    __tablename__ = "biz_knowledge_document"

    id: Mapped[int] = mapped_column(BigInteger, primary_key=True)
    knowledge_base_id: Mapped[int] = mapped_column(BigInteger, nullable=False)
    account_id: Mapped[int | None] = mapped_column(BigInteger, nullable=True)
    title: Mapped[str] = mapped_column(String(255), nullable=False)
    source_type: Mapped[int] = mapped_column(Integer, nullable=False)  # 1=UPLOAD 2=URL 3=MANUAL
    file_name: Mapped[str | None] = mapped_column(String(255), nullable=True)
    file_path: Mapped[str | None] = mapped_column(String(512), nullable=True)
    mime_type: Mapped[str | None] = mapped_column(String(128), nullable=True)
    content_hash: Mapped[str | None] = mapped_column(String(64), nullable=True)
    status: Mapped[int] = mapped_column(Integer, nullable=False, default=1)  # 1=PENDING 2=PARSING 3=VECTORIZED 4=FAILED
    chunk_count: Mapped[int] = mapped_column(Integer, nullable=False, default=0)
    last_error: Mapped[str | None] = mapped_column(String(500), nullable=True)
    created_at: Mapped[datetime | None] = mapped_column(DateTime, nullable=True)
    updated_at: Mapped[datetime | None] = mapped_column(DateTime, nullable=True)
    created_by: Mapped[int] = mapped_column(BigInteger, nullable=False, default=0)
    updated_by: Mapped[int] = mapped_column(BigInteger, nullable=False, default=0)


class KnowledgeChunk(Base):
    __tablename__ = "biz_knowledge_chunk"

    id: Mapped[int] = mapped_column(BigInteger, primary_key=True, autoincrement=True)
    document_id: Mapped[int] = mapped_column(BigInteger, nullable=False)
    knowledge_base_id: Mapped[int] = mapped_column(BigInteger, nullable=False)
    chunk_index: Mapped[int] = mapped_column(Integer, nullable=False, default=0)
    content: Mapped[str] = mapped_column(Text, nullable=False)
    content_length: Mapped[int] = mapped_column(Integer, nullable=True, default=0)
    vector_id: Mapped[str | None] = mapped_column(String(64), nullable=True)
    status: Mapped[int] = mapped_column(Integer, nullable=False, default=1)  # 1=PENDING 2=VECTORIZED 3=FAILED
    last_error: Mapped[str | None] = mapped_column(String(1000), nullable=True)
    created_at: Mapped[datetime | None] = mapped_column(DateTime, nullable=True)
    updated_at: Mapped[datetime | None] = mapped_column(DateTime, nullable=True)
    created_by: Mapped[int] = mapped_column(BigInteger, nullable=False, default=0)
    updated_by: Mapped[int] = mapped_column(BigInteger, nullable=False, default=0)


class KnowledgeChunkTask(Base):
    __tablename__ = "biz_knowledge_chunk_task"

    id: Mapped[int] = mapped_column(BigInteger, primary_key=True)
    knowledge_base_id: Mapped[int] = mapped_column(BigInteger, nullable=False)
    document_id: Mapped[int] = mapped_column(BigInteger, nullable=False)
    task_type: Mapped[int] = mapped_column(Integer, nullable=False)  # 1=PARSE 2=EMBED 3=REINDEX 4=DELETE_VECTOR
    status: Mapped[int] = mapped_column(Integer, nullable=False, default=1)  # 1=PENDING 2=RUNNING 3=SUCCESS 4=FAILED
    retry_count: Mapped[int] = mapped_column(Integer, nullable=False, default=0)
    last_error: Mapped[str | None] = mapped_column(String(500), nullable=True)
    started_at: Mapped[datetime | None] = mapped_column(DateTime, nullable=True)
    finished_at: Mapped[datetime | None] = mapped_column(DateTime, nullable=True)
    created_at: Mapped[datetime | None] = mapped_column(DateTime, nullable=True)
    updated_at: Mapped[datetime | None] = mapped_column(DateTime, nullable=True)
    created_by: Mapped[int] = mapped_column(BigInteger, nullable=False, default=0)
    updated_by: Mapped[int] = mapped_column(BigInteger, nullable=False, default=0)