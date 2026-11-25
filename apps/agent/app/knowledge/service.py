"""知识库域业务逻辑 —— 对齐 Java KnowledgeServiceImpl。

同步实现（FastAPI 在 threadpool 中跑同步路由），直接用 SQLAlchemy Session + Milvus + gateway。
错误串、状态码、切片算法、检索流程均与 Java 逐字对齐，保证前端无缝切换。
"""

from __future__ import annotations

import logging
import re
import uuid
from datetime import datetime
from typing import Any

from sqlalchemy import func
from sqlalchemy.orm import Session

from app.ai.gateway import AiGateway
from app.ai.provider_registry import AiProviderRegistry
from app.common.response import BusinessException, ErrorCode
from app.config import settings
from app.knowledge import chunker
from app.knowledge.enums import (
    ChunkTaskStatus,
    ChunkTaskType,
    KnowledgeChunkStatus,
    KnowledgeDocStatus,
    KnowledgeSourceType,
    KnowledgeVisibility,
)
from app.knowledge.models import KnowledgeBase, KnowledgeChunk, KnowledgeChunkTask, KnowledgeDocument
from app.knowledge.vector_store import get_vector_store

logger = logging.getLogger("record.ai.knowledge")

_ENABLED = 1  # CommonStatus.ENABLED（biz_knowledge_base.status）
_SUPPORTED_EXTS = (".pdf", ".docx", ".txt", ".md")
_RAG_SYSTEM_PROMPT = (
    "你是 lifeRecord 的知识库助手。请基于以下提供的文档上下文回答用户问题。"
    "如果上下文信息不足以回答，请坦诚告知，不要编造。回答应简洁、准确，必要时引用文档标题。"
)


class KnowledgeService:
    def __init__(self, registry: AiProviderRegistry, gateway: AiGateway) -> None:
        self._registry = registry
        self._gateway = gateway

    # ── 知识库 CRUD ──

    def create_base(self, session: Session, user_id: int, name: str, code: str | None, description: str | None,
                    visibility: KnowledgeVisibility) -> KnowledgeBase:
        final_code = self._normalize_code(code, name)
        self._ensure_code_unique(session, final_code)
        now = datetime.now()
        row = KnowledgeBase(
            account_id=user_id,
            name=name.strip(),
            code=final_code,
            description=(description or "").strip() or None,
            status=_ENABLED,
            visibility=int(visibility),
            created_at=now,
            updated_at=now,
            created_by=user_id,
            updated_by=user_id,
        )
        session.add(row)
        session.commit()
        return row

    def list_bases(self, session: Session, user_id: int) -> list[KnowledgeBase]:
        return (
            session.query(KnowledgeBase)
            .filter(KnowledgeBase.account_id == user_id)
            .order_by(KnowledgeBase.id.desc())
            .all()
        )

    def require_owned_base(self, session: Session, user_id: int, base_id: int) -> KnowledgeBase:
        base = session.get(KnowledgeBase, base_id)
        if base is None or base.account_id != user_id:
            raise BusinessException(ErrorCode.KNOWLEDGE_ERROR, "知识库不存在或无权限访问")
        if base.status != _ENABLED:
            raise BusinessException(ErrorCode.KNOWLEDGE_ERROR, "知识库已被停用")
        return base

    # ── 文档 ──

    def create_document(self, session: Session, user_id: int, base_id: int, title: str,
                        source_type: KnowledgeSourceType, file_path: str | None,
                        mime_type: str | None) -> KnowledgeDocument:
        base = self.require_owned_base(session, user_id, base_id)
        if not file_path and source_type != KnowledgeSourceType.MANUAL:
            raise BusinessException(ErrorCode.KNOWLEDGE_ERROR, "文档路径不能为空")
        now = datetime.now()
        doc = KnowledgeDocument(
            knowledge_base_id=base.id,
            account_id=user_id,
            title=title.strip(),
            source_type=int(source_type),
            file_path=(file_path or "").strip() or None,
            mime_type=(mime_type or "").strip() or None,
            status=int(KnowledgeDocStatus.PENDING),
            chunk_count=0,
            created_at=now,
            updated_at=now,
            created_by=user_id,
            updated_by=user_id,
        )
        session.add(doc)
        session.flush()
        task = KnowledgeChunkTask(
            knowledge_base_id=base.id,
            document_id=doc.id,
            task_type=int(ChunkTaskType.PARSE),
            status=int(ChunkTaskStatus.PENDING),
            retry_count=0,
            created_at=now,
            updated_at=now,
            created_by=user_id,
            updated_by=user_id,
        )
        session.add(task)
        session.commit()
        return doc

    def list_documents(self, session: Session, user_id: int, base_id: int) -> list[KnowledgeDocument]:
        self.require_owned_base(session, user_id, base_id)
        return (
            session.query(KnowledgeDocument)
            .filter(KnowledgeDocument.knowledge_base_id == base_id)
            .order_by(KnowledgeDocument.id.desc())
            .all()
        )

    def list_tasks(self, session: Session, user_id: int, base_id: int,
                   document_id: int | None) -> list[KnowledgeChunkTask]:
        self.require_owned_base(session, user_id, base_id)
        query = session.query(KnowledgeChunkTask).filter(KnowledgeChunkTask.knowledge_base_id == base_id)
        if document_id:
            query = query.filter(KnowledgeChunkTask.document_id == document_id)
        return query.order_by(KnowledgeChunkTask.id.desc()).all()

    def upload_document(self, session: Session, user_id: int, base_id: int, title: str | None,
                        filename: str, content_bytes: bytes) -> dict[str, Any]:
        """上传文档 → 切片 → 向量化入库（同步，与 Java uploadDocument 流程一致）。"""
        base = self.require_owned_base(session, user_id, base_id)
        self._check_supported_file(filename)
        text_content = self._read_text(content_bytes)
        doc_title = (title or filename or "").strip() or filename
        now = datetime.now()
        doc = KnowledgeDocument(
            knowledge_base_id=base.id,
            account_id=user_id,
            title=doc_title,
            source_type=int(KnowledgeSourceType.UPLOAD),
            file_name=filename,
            status=int(KnowledgeDocStatus.PENDING),
            chunk_count=0,
            created_at=now,
            updated_at=now,
            created_by=user_id,
            updated_by=user_id,
        )
        session.add(doc)
        session.flush()
        task = KnowledgeChunkTask(
            knowledge_base_id=base.id,
            document_id=doc.id,
            task_type=int(ChunkTaskType.PARSE),
            status=int(ChunkTaskStatus.RUNNING),
            retry_count=0,
            started_at=datetime.now(),
            created_at=now,
            updated_at=now,
            created_by=user_id,
            updated_by=user_id,
        )
        session.add(task)
        session.commit()

        try:
            chunks = chunker.split_text(text_content, settings.rag_chunk_size, settings.rag_chunk_overlap)
            if not chunks:
                raise BusinessException(ErrorCode.KNOWLEDGE_ERROR, "文档解析后无有效内容")

            embedding_provider = self._registry.resolve_embedding_provider(user_id, None)
            self._check_dimension_match(embedding_provider)

            vectors = self._gateway.embed_all(embedding_provider, chunks)
            vector_store = get_vector_store()

            chunk_ids: list[int] = []
            for index, chunk_content in enumerate(chunks):
                chunk_row = KnowledgeChunk(
                    document_id=doc.id,
                    knowledge_base_id=base.id,
                    chunk_index=index,
                    content=chunk_content,
                    content_length=len(chunk_content),
                    status=int(KnowledgeChunkStatus.PENDING),
                    created_at=datetime.now(),
                    updated_at=datetime.now(),
                    created_by=user_id,
                    updated_by=user_id,
                )
                session.add(chunk_row)
                session.flush()
                chunk_ids.append(chunk_row.id)

            vector_ids = [str(cid) for cid in chunk_ids]
            metadata = [
                {
                    "user_id": user_id,
                    "knowledge_base_id": base.id,
                    "document_id": doc.id,
                    "chunk_index": i,
                }
                for i in range(len(chunk_ids))
            ]
            vector_store.add(vector_ids, vectors, metadata)

            for cid in chunk_ids:
                created_chunk = session.get(KnowledgeChunk, cid)
                if created_chunk is not None:
                    created_chunk.vector_id = str(cid)
                    created_chunk.status = int(KnowledgeChunkStatus.VECTORIZED)
            doc.status = int(KnowledgeDocStatus.VECTORIZED)
            doc.chunk_count = len(chunks)
            task.status = int(ChunkTaskStatus.SUCCESS)
            task.finished_at = datetime.now()
            session.commit()
            return {"documentId": doc.id, "chunkCount": len(chunks)}
        except Exception as exc:
            session.rollback()
            self._mark_document_failed(session, doc.id, task.id, exc)
            msg = getattr(exc, "message", None) or str(exc)
            raise BusinessException(ErrorCode.KNOWLEDGE_ERROR, f"文档处理失败: {msg}") from exc

    # ── 检索 / RAG ──

    def search_chunks(self, session: Session, user_id: int, base_id: int, query: str,
                      top_k: int) -> dict[str, Any]:
        self.require_owned_base(session, user_id, base_id)
        if not query or not query.strip():
            return {"hits": [], "totalHits": 0}
        safe_top_k = min(max(top_k, 1), 20)
        embedding_provider = self._registry.resolve_embedding_provider(user_id, None)
        query_vector = self._gateway.embed_all(embedding_provider, [query.strip()])[0]
        vector_store = get_vector_store()
        fetch_size = min(safe_top_k * 4, 64)
        hits = vector_store.search(
            query_vector=query_vector,
            top_k=safe_top_k,
            user_id=user_id,
            knowledge_base_id=base_id,
            min_score=settings.rag_similarity_threshold,
            fetch_size=fetch_size,
        )
        hit_vos: list[dict[str, Any]] = []
        for hit in hits:
            chunk_row = session.get(KnowledgeChunk, hit.chunk_id)
            doc_row = session.get(KnowledgeDocument, hit.document_id)
            hit_vos.append(
                {
                    "chunkId": hit.chunk_id,
                    "documentId": hit.document_id,
                    "documentTitle": (doc_row.title if doc_row else None) or "未知文档",
                    "chunkIndex": hit.chunk_index,
                    "content": chunk_row.content if chunk_row else "",
                    "relevanceScore": hit.score,
                }
            )
        return {"hits": hit_vos, "totalHits": len(hit_vos)}

    def ask_rag(self, session: Session, user_id: int, base_id: int, question: str,
                top_k: int | None) -> dict[str, Any]:
        self.require_owned_base(session, user_id, base_id)
        safe_top_k = min(max(top_k if top_k is not None else settings.rag_top_k, 1), 20)
        search_result = self.search_chunks(session, user_id, base_id, question, safe_top_k)
        hits: list[dict[str, Any]] = search_result["hits"]
        if not hits:
            return {
                "answer": "知识库中未找到与问题相关的文档内容。",
                "references": [],
                "referenceCount": 0,
            }
        context = "\n\n---\n\n".join(f"【文档：{h['documentTitle']}】\n{h['content']}" for h in hits)
        user_prompt = (
            f"以下是知识库中的相关文档内容：\n\n{context}\n\n"
            f"用户问题：{question}\n\n"
            "请基于以上上下文回答问题。\n如果引用到了某篇文档的内容，请在回答末尾标注引用来源 [文档：xxx]。"
        )
        chat_provider = self._registry.resolve_chat_provider(user_id, None)
        try:
            answer = self._gateway.chat_text(chat_provider, None, _RAG_SYSTEM_PROMPT, user_prompt)
        except BusinessException as exc:
            raise BusinessException(ErrorCode.KNOWLEDGE_ERROR, f"AI 回答生成失败：{exc.message}") from exc
        if not answer.strip():
            raise BusinessException(ErrorCode.KNOWLEDGE_ERROR, "AI 未能生成回答，请稍后重试。")
        return {"answer": answer, "references": hits, "referenceCount": len(hits)}

    # ── 内部辅助 ──

    def _normalize_code(self, raw_code: str | None, name: str) -> str:
        if raw_code and raw_code.strip():
            return raw_code.strip().lower()
        name_part = re.sub(r"[^a-z0-9]+", "-", (name or "").lower()).strip("-") or "kb"
        suffix = uuid.uuid4().hex[:8]
        return f"{name_part}-{suffix}"

    def _ensure_code_unique(self, session: Session, code: str) -> None:
        count = session.query(func.count(KnowledgeBase.id)).filter(KnowledgeBase.code == code).scalar()
        if count and count > 0:
            raise BusinessException(ErrorCode.KNOWLEDGE_ERROR, "知识库编码已存在")

    def _check_supported_file(self, filename: str) -> None:
        lower = (filename or "").lower()
        if not any(lower.endswith(ext) for ext in _SUPPORTED_EXTS):
            raise BusinessException(ErrorCode.KNOWLEDGE_ERROR, "不支持的文件类型，仅支持 PDF / DOCX / TXT / MD")

    def _read_text(self, content_bytes: bytes) -> str:
        """按 UTF-8 读取上传内容（与 Java BufferedReader 行为一致；二进制 PDF/DOCX 是既有局限）。"""
        try:
            return content_bytes.decode("utf-8")
        except UnicodeDecodeError:
            return content_bytes.decode("utf-8", errors="replace")

    def _check_dimension_match(self, embedding_provider: Any) -> None:
        declared = getattr(embedding_provider, "embedding_dimensions", None)
        if declared and declared != settings.milvus_dimension:
            raise BusinessException(
                ErrorCode.KNOWLEDGE_ERROR,
                f"供应商「{embedding_provider.name}」的向量维度({declared})"
                f"与知识库向量库维度({settings.milvus_dimension})不一致，请在模型设置中调整 embedding-dimensions",
            )

    def _mark_document_failed(self, session: Session, doc_id: int, task_id: int, exc: Exception) -> None:
        try:
            msg = (getattr(exc, "message", None) or str(exc))[:500]
            doc = session.get(KnowledgeDocument, doc_id)
            if doc is not None:
                doc.status = int(KnowledgeDocStatus.FAILED)
                doc.last_error = msg
            task = session.get(KnowledgeChunkTask, task_id)
            if task is not None:
                task.status = int(ChunkTaskStatus.FAILED)
                task.last_error = msg
                task.finished_at = datetime.now()
            session.commit()
        except Exception:  # noqa: BLE001 - 失败标记不能反过来掩盖原异常
            logger.exception("标记文档失败状态时出错 documentId=%s", doc_id)


_service: KnowledgeService | None = None


def get_knowledge_service() -> KnowledgeService:
    if _service is None:
        raise RuntimeError("知识库服务未初始化，请先调用 init_knowledge_service")
    return _service


def init_knowledge_service(registry: AiProviderRegistry, gateway: AiGateway) -> KnowledgeService:
    global _service
    _service = KnowledgeService(registry, gateway)
    return _service