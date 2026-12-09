"""供应商解析 —— 对齐 Java AiProviderRegistry + ResolvedAiProvider。

职责：从 MySQL（biz_ai_user_provider 用户绑定 + biz_ai_provider 系统内置）解析出可直接调用的供应商对象。
错误串、缓存 TTL、指纹算法均对齐 Java，保证前端行为一致。
"""

from __future__ import annotations

import hashlib
import json
import logging
import time
from collections.abc import Callable
from dataclasses import dataclass
from typing import Any

from sqlalchemy import text

from app.ai import crypto
from app.common.response import BusinessException, ErrorCode

logger = logging.getLogger("record.ai.registry")

SCOPE_USER = "USER"
SCOPE_SYSTEM = "SYSTEM"
CACHE_TTL_SECONDS = 30
DEFAULT_PROTOCOL = "openai-compatible"


@dataclass(frozen=True)
class AiModelSpec:
    id: str = ""
    name: str = ""
    supports_chat: bool = True
    supports_embedding: bool = False

    @staticmethod
    def parse(item: dict[str, Any]) -> AiModelSpec:
        return AiModelSpec(
            id=str(item.get("id", "")),
            name=str(item.get("name", "")),
            supports_chat=bool(item.get("supports_chat", True)),
            supports_embedding=bool(item.get("supports_embedding", False)),
        )


@dataclass(frozen=True)
class ResolvedAiProvider:
    """解析后的供应商：可直接喂给 gateway 调 OpenAI 兼容接口。"""

    id: int
    scope: str
    name: str
    protocol: str
    base_url: str
    api_key: str | None
    chat_model: str
    vision_model: str | None
    embedding_model: str | None
    embedding_dimensions: int | None
    models: list[AiModelSpec]
    headers: dict[str, str]
    is_default: bool
    config_fingerprint: str

    def has_embedding(self) -> bool:
        return bool(self.embedding_model and self.embedding_model.strip())

    def effective_chat_model(self, requested_model: str | None) -> str | None:
        if requested_model and requested_model.strip():
            return requested_model.strip()
        if self.chat_model and self.chat_model.strip():
            return self.chat_model.strip()
        return None

    def describe(self) -> str:
        return f"{self.name}(#{self.id})"


class AiProviderRegistry:
    """带 30s 进程内缓存的供应商解析器。DB 是唯一事实源。"""

    def __init__(self, session_factory: Callable[[], Any]) -> None:
        self._session_factory = session_factory
        # (uid, scope_key) -> (timestamp, rows)
        self._user_cache: dict[int, tuple[float, list[ResolvedAiProvider]]] = {}
        self._system_cache: tuple[float, list[ResolvedAiProvider]] | None = None

    # ── 对外解析 ──
    def resolve_chat_provider(self, user_id: int, requested_provider_id: int | None) -> ResolvedAiProvider:
        if requested_provider_id:
            for row in self._load_user_rows(user_id):
                if row.id == requested_provider_id:
                    return row
            for row in self._load_system_rows():
                if row.id == requested_provider_id:
                    return row
            raise BusinessException(ErrorCode.NOT_FOUND, "模型供应商不存在或不可用")
        user_rows = self._load_user_rows(user_id)
        if user_rows:
            return user_rows[0]
        system_rows = self._load_system_rows()
        if system_rows:
            return system_rows[0]
        raise BusinessException(
            ErrorCode.AI_PROVIDER_NOT_BOUND,
            "请先在「模型设置」中绑定模型供应商后再使用 AI 功能",
        )

    def resolve_all_for_owner(self, user_id: int) -> list[ResolvedAiProvider]:
        """用户级 + 系统级全部可用供应商（拉模型/管理场景按 id 定位用）。"""
        return self._load_user_rows(user_id) + self._load_system_rows()

    def resolve_embedding_provider(self, user_id: int, requested_provider_id: int | None) -> ResolvedAiProvider:
        if requested_provider_id:
            candidates = self._load_user_rows(user_id) + self._load_system_rows()
            for row in candidates:
                if row.id == requested_provider_id:
                    if not row.has_embedding():
                        raise BusinessException(
                            ErrorCode.AI_ERROR,
                            f"供应商「{row.name}」未配置向量（embedding）模型，无法用于知识库",
                        )
                    return row
            raise BusinessException(ErrorCode.NOT_FOUND, "模型供应商不存在或不可用")
        user_rows = [r for r in self._load_user_rows(user_id) if r.has_embedding()]
        if user_rows:
            return user_rows[0]
        system_rows = [r for r in self._load_system_rows() if r.has_embedding()]
        if system_rows:
            return system_rows[0]
        raise BusinessException(
            ErrorCode.AI_PROVIDER_NOT_BOUND,
            "请先绑定支持向量（embedding）模型的供应商后再使用知识库功能",
        )

    def invalidate(self, user_id: int | None = None) -> None:
        if user_id is None:
            self._user_cache.clear()
            self._system_cache = None
            return
        self._user_cache.pop(user_id, None)
        self._system_cache = None

    # ── 行加载 ──
    def _load_user_rows(self, user_id: int) -> list[ResolvedAiProvider]:
        cached = self._user_cache.get(user_id)
        if cached and time.monotonic() - cached[0] < CACHE_TTL_SECONDS:
            return cached[1]
        rows = self._query_user_rows(user_id)
        self._user_cache[user_id] = (time.monotonic(), rows)
        return rows

    def _load_system_rows(self) -> list[ResolvedAiProvider]:
        cached = self._system_cache
        if cached and time.monotonic() - cached[0] < CACHE_TTL_SECONDS:
            return cached[1]
        rows = self._query_system_rows()
        self._system_cache = (time.monotonic(), rows)
        return rows

    def _query_user_rows(self, user_id: int) -> list[ResolvedAiProvider]:
        sql = text(
            "SELECT * FROM biz_ai_user_provider WHERE user_id = :uid "
            "ORDER BY is_default DESC, id ASC"
        )
        out: list[ResolvedAiProvider] = []
        with self._session_factory() as session:
            for row in session.execute(sql, {"uid": user_id}).mappings():
                out.append(self._to_resolved(row, SCOPE_USER))
        return out

    def _query_system_rows(self) -> list[ResolvedAiProvider]:
        sql = text("SELECT * FROM biz_ai_provider WHERE enabled = 1 ORDER BY is_default DESC, id ASC")
        out: list[ResolvedAiProvider] = []
        with self._session_factory() as session:
            for row in session.execute(sql).mappings():
                out.append(self._to_resolved(row, SCOPE_SYSTEM))
        return out

    # ── 行 -> Resolved ──
    def _to_resolved(self, row: Any, scope: str) -> ResolvedAiProvider:
        d = dict(row)
        name = str(d.get("name", ""))
        protocol = (d.get("protocol") or "").strip() or DEFAULT_PROTOCOL
        base_url = str(d.get("base_url", "")).strip()
        chat_model = str(d.get("chat_model", "")).strip()
        vision_model = (d.get("vision_model") or "").strip() or None
        embedding_model = (d.get("embedding_model") or "").strip() or None
        embedding_dimensions = d.get("embedding_dimensions")

        api_key: str | None = None
        cipher = d.get("api_key_cipher") or ""
        if cipher:
            try:
                api_key = crypto.decrypt(cipher)
            except Exception:  # noqa: BLE001 - 解密失败不阻断（对齐 Java，仅日志）
                logger.exception("供应商 %s API Key 解密失败", name)
                api_key = None

        models_json_raw = d.get("models_json") or ""
        headers_json_raw = d.get("headers_json") or ""
        models = self._parse_models(models_json_raw)
        headers = self._parse_headers(headers_json_raw)
        key_hint = crypto.hint(api_key)
        fingerprint_src = "|".join(
            [protocol, base_url, api_key or "", headers_json_raw, models_json_raw, key_hint or "", vision_model or ""]
        )
        fingerprint = hashlib.sha256(fingerprint_src.encode("utf-8")).hexdigest()

        return ResolvedAiProvider(
            id=int(d["id"]),
            scope=scope,
            name=name,
            protocol=protocol,
            base_url=base_url,
            api_key=api_key,
            chat_model=chat_model,
            vision_model=vision_model,
            embedding_model=embedding_model,
            embedding_dimensions=int(embedding_dimensions) if embedding_dimensions is not None else None,
            models=models,
            headers=headers,
            is_default=bool(d.get("is_default")),
            config_fingerprint=fingerprint,
        )

    @staticmethod
    def _parse_models(raw: str) -> list[AiModelSpec]:
        if not raw:
            return []
        try:
            data = json.loads(raw)
            return [AiModelSpec.parse(item) for item in data if isinstance(item, dict)]
        except json.JSONDecodeError:
            logger.warning("models_json 解析失败：%s", raw)
            return []

    @staticmethod
    def _parse_headers(raw: str) -> dict[str, str]:
        if not raw:
            return {}
        try:
            data = json.loads(raw)
            return {str(k): str(v) for k, v in data.items()} if isinstance(data, dict) else {}
        except json.JSONDecodeError:
            logger.warning("headers_json 解析失败：%s", raw)
            return {}


# 模块级单例，由 main.py 注入 session_factory
_registry: AiProviderRegistry | None = None


def get_registry() -> AiProviderRegistry:
    if _registry is None:
        raise BusinessException(ErrorCode.SYSTEM_ERROR, "供应商解析器未初始化")
    return _registry


def init_registry(session_factory: Callable[[], Any]) -> AiProviderRegistry:
    global _registry
    _registry = AiProviderRegistry(session_factory)
    return _registry
