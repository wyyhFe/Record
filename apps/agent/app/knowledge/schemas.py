"""知识库域请求/响应模型（对齐 Java DTO/VO 字段名，JSON 用 camelCase）。"""

from __future__ import annotations

from typing import Any

from pydantic import BaseModel, ConfigDict, Field

from app.knowledge.enums import ChunkTaskStatus, ChunkTaskType, KnowledgeSourceType, KnowledgeVisibility


class CreateKnowledgeBaseRequest(BaseModel):
    model_config = ConfigDict(populate_by_name=True)

    name: str = Field(min_length=1, max_length=128)
    code: str | None = Field(default=None, max_length=64)
    description: str | None = Field(default=None, max_length=255)
    visibility: KnowledgeVisibility = KnowledgeVisibility.PRIVATE


class CreateDocumentRequest(BaseModel):
    model_config = ConfigDict(populate_by_name=True)

    knowledge_base_id: int = Field(alias="knowledgeBaseId")
    title: str = Field(min_length=1, max_length=255)
    source_type: KnowledgeSourceType = Field(alias="sourceType", default=KnowledgeSourceType.MANUAL)
    file_path: str | None = Field(default=None, alias="filePath", max_length=512)
    mime_type: str | None = Field(default=None, alias="mimeType", max_length=128)


class ChunkHitVO(BaseModel):
    chunk_id: int = Field(alias="chunkId")
    document_id: int = Field(alias="documentId")
    document_title: str = Field(alias="documentTitle")
    chunk_index: int = Field(alias="chunkIndex")
    content: str
    relevance_score: float = Field(alias="relevanceScore")


class SearchResponseVO(BaseModel):
    hits: list[ChunkHitVO]
    total_hits: int = Field(alias="totalHits")


class RagAskRequest(BaseModel):
    model_config = ConfigDict(populate_by_name=True)

    knowledge_base_id: int = Field(alias="knowledgeBaseId")
    question: str = Field(min_length=1, max_length=1000)
    top_k: int | None = Field(default=None, alias="topK")


class RagAnswerVO(BaseModel):
    answer: str
    references: list[ChunkHitVO]
    reference_count: int = Field(alias="referenceCount")


def knowledge_base_vo(row: Any) -> dict[str, Any]:
    """把 KnowledgeBase ORM 行转成 camelCase VO dict。"""
    return {
        "id": row.id,
        "name": row.name,
        "code": row.code,
        "description": row.description or "",
        "status": row.status,
        "visibility": row.visibility,
        "documentCount": None,
        "createdAt": row.created_at.isoformat() if row.created_at else None,
        "updatedAt": row.updated_at.isoformat() if row.updated_at else None,
    }


def knowledge_document_vo(row: Any) -> dict[str, Any]:
    return {
        "id": row.id,
        "knowledgeBaseId": row.knowledge_base_id,
        "title": row.title,
        "sourceType": row.source_type,
        "fileName": row.file_name or "",
        "status": row.status,
        "chunkCount": row.chunk_count,
        "lastError": row.last_error,
        "createdAt": row.created_at.isoformat() if row.created_at else None,
        "updatedAt": row.updated_at.isoformat() if row.updated_at else None,
    }


def chunk_task_vo(row: Any) -> dict[str, Any]:
    return {
        "id": row.id,
        "knowledgeBaseId": row.knowledge_base_id,
        "documentId": row.document_id,
        "taskType": row.task_type,
        "status": row.status,
        "retryCount": row.retry_count,
        "lastError": row.last_error,
        "startedAt": row.started_at.isoformat() if row.started_at else None,
        "finishedAt": row.finished_at.isoformat() if row.finished_at else None,
    }


__all__ = [
    "ChunkHitVO",
    "ChunkTaskStatus",
    "ChunkTaskType",
    "CreateDocumentRequest",
    "CreateKnowledgeBaseRequest",
    "KnowledgeSourceType",
    "KnowledgeVisibility",
    "RagAnswerVO",
    "RagAskRequest",
    "SearchResponseVO",
    "chunk_task_vo",
    "knowledge_base_vo",
    "knowledge_document_vo",
]