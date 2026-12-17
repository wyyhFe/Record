"""Milvus 向量库封装（pymilvus 直连，对齐 Java AiVectorConfig / MilvusEmbeddingStore 用途）。

schema（自管，Python 是唯一写入方）：
- id: VarChar(64) 主键（= biz_knowledge_chunk.id 的字符串形式，与 Java vector_id 约定一致）
- vector: FloatVector(dimension)
- user_id / knowledge_base_id / document_id / chunk_index: Int64 标量字段
  （沿用 Java「客户端过滤」策略：多取一批，再按 user_id+knowledge_base_id 过滤，避免 Milvus expr 兼容性问题）

说明：Java 侧用 langchain4j MilvusEmbeddingStore，其内部把 metadata 存为 JSON/动态字段。
Python 侧不依赖那种内部格式，改用显式标量字段，检索后内容仍从 MySQL 取（chunk_id 关联）。
若历史上有 Java 写入的旧 collection 且字段布局不同，需重建（该功能此前默认关闭，通常无存量数据）。
"""

from __future__ import annotations

import logging
from dataclasses import dataclass
from typing import Any

from app.core.common.response import BusinessException, ErrorCode
from app.core.config import settings

logger = logging.getLogger("record.ai.vector")

_ID_FIELD = "id"
_VECTOR_FIELD = "vector"
_UID_FIELD = "user_id"
_KB_FIELD = "knowledge_base_id"
_DOC_FIELD = "document_id"
_IDX_FIELD = "chunk_index"
_ID_MAX_LEN = 64
_IVF_NLIST = 128
_IVF_NPROBE = 16


@dataclass
class VectorHit:
    chunk_id: int
    document_id: int
    knowledge_base_id: int
    chunk_index: int
    score: float


class VectorStore:
    """Milvus 连接 + collection 增删查（惰性连接，首次使用时建立）。"""

    def __init__(self) -> None:
        self._connected = False
        self._collection = None

    # ── 配置门禁 ──

    @staticmethod
    def require_enabled() -> None:
        if not settings.app_ai_vector_enabled:
            raise BusinessException(
                ErrorCode.KNOWLEDGE_ERROR,
                "向量库未启用（app.ai.vector.enabled=false）：文档上传/检索需要 Milvus，"
                "请先启动 Milvus 并将该开关设为 true（或环境变量 APP_AI_VECTOR_ENABLED=true）后重启",
            )

    # ── 连接与 collection ──

    def _ensure_connected(self) -> None:
        if self._connected:
            return
        self.require_enabled()
        from pymilvus import connections

        connections.connect(
            host=settings.milvus_host,
            port=str(settings.milvus_port),
            user=settings.milvus_username,
            password=settings.milvus_password,
            db_name=settings.milvus_database,
        )
        self._connected = True

    def _get_collection(self) -> Any:
        """返回已加载的 collection；不存在则按 schema 建表并建索引。"""
        self._ensure_connected()
        if self._collection is not None:
            return self._collection
        from pymilvus import Collection, utility

        name = settings.milvus_collection
        collection = Collection(name) if utility.has_collection(name) else self._create_collection(name)
        collection.load()
        self._collection = collection
        return collection

    def _create_collection(self, name: str) -> Any:
        from pymilvus import Collection, CollectionSchema, DataType, FieldSchema, utility

        fields = [
            FieldSchema(name=_ID_FIELD, dtype=DataType.VARCHAR, is_primary=True, max_length=_ID_MAX_LEN),
            FieldSchema(name=_VECTOR_FIELD, dtype=DataType.FLOAT_VECTOR, dim=settings.milvus_dimension),
            FieldSchema(name=_UID_FIELD, dtype=DataType.INT64),
            FieldSchema(name=_KB_FIELD, dtype=DataType.INT64),
            FieldSchema(name=_DOC_FIELD, dtype=DataType.INT64),
            FieldSchema(name=_IDX_FIELD, dtype=DataType.INT64),
        ]
        schema = CollectionSchema(fields=fields, description="lifeRecord knowledge chunk vectors")
        collection = Collection(name, schema)
        index_params = {
            "index_type": settings.milvus_index_type,
            "metric_type": settings.milvus_metric_type,
            "params": {"nlist": _IVF_NLIST},
        }
        collection.create_index(field_name=_VECTOR_FIELD, index_params=index_params)
        utility.wait_for_index_building_complete(name)
        logger.info("已创建 Milvus collection：%s（dim=%s）", name, settings.milvus_dimension)
        return collection

    # ── 写入 / 检索 ──

    def add(
        self,
        vector_ids: list[str],
        vectors: list[list[float]],
        metadata: list[dict[str, int]],
    ) -> None:
        """批量写入向量；metadata 每项含 user_id/knowledge_base_id/document_id/chunk_index。"""
        if not vector_ids:
            return
        collection = self._get_collection()
        rows = [
            {
                _ID_FIELD: vector_ids[i],
                _VECTOR_FIELD: vectors[i],
                _UID_FIELD: int(metadata[i]["user_id"]),
                _KB_FIELD: int(metadata[i]["knowledge_base_id"]),
                _DOC_FIELD: int(metadata[i]["document_id"]),
                _IDX_FIELD: int(metadata[i]["chunk_index"]),
            }
            for i in range(len(vector_ids))
        ]
        collection.insert(rows)
        collection.flush()

    def search(
        self,
        query_vector: list[float],
        top_k: int,
        user_id: int,
        knowledge_base_id: int,
        min_score: float,
        fetch_size: int,
    ) -> list[VectorHit]:
        """检索并做客户端 user_id+knowledge_base_id 过滤，最多返回 top_k 条（分数 >= min_score）。"""
        collection = self._get_collection()
        search_params = {"metric_type": settings.milvus_metric_type, "params": {"nprobe": _IVF_NPROBE}}
        results = collection.search(
            data=[query_vector],
            anns_field=_VECTOR_FIELD,
            param=search_params,
            limit=fetch_size,
            output_fields=[_UID_FIELD, _KB_FIELD, _DOC_FIELD, _IDX_FIELD],
        )
        hits: list[VectorHit] = []
        if not results:
            return hits
        for result in results[0]:
            score = float(result.score)
            if score < min_score:
                continue
            fields = result.entity.get() if hasattr(result.entity, "get") else {}
            if not isinstance(fields, dict):
                continue
            if int(fields.get(_UID_FIELD, -1)) != user_id:
                continue
            if int(fields.get(_KB_FIELD, -1)) != knowledge_base_id:
                continue
            hits.append(
                VectorHit(
                    chunk_id=int(result.id),
                    document_id=int(fields.get(_DOC_FIELD, 0)),
                    knowledge_base_id=knowledge_base_id,
                    chunk_index=int(fields.get(_IDX_FIELD, 0)),
                    score=score,
                )
            )
            if len(hits) >= top_k:
                break
        return hits


_store: VectorStore | None = None


def get_vector_store() -> VectorStore:
    global _store
    if _store is None:
        _store = VectorStore()
    return _store