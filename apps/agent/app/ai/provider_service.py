"""供应商管理 —— 用户级绑定 + 系统级内置（admin 维护），同表 biz_ai_provider。

- 用户级（user_id > 0）：save/list/delete/set_default/list_models/test，按 user_id 归属。
- 系统级（user_id = 0）：admin 专用 save_system/list_system/delete_system/set_system_default，
  作为全局兜底；由 admin_provider_router（AdminId 守卫）暴露。
写操作后统一 registry.invalidate 保证缓存一致性。
"""

from __future__ import annotations

import json
import logging
import time
from collections.abc import Callable
from typing import Any

from sqlalchemy import text

from app.ai import crypto
from app.ai.gateway import PROTOCOL_ANTHROPIC, AiGateway
from app.ai.provider_registry import (
    DEFAULT_PROTOCOL,
    SCOPE_SYSTEM,
    SCOPE_USER,
    AiProviderRegistry,
    ResolvedAiProvider,
)
from app.ai.provider_schemas import (
    AiModelOptionVO,
    AiModelSpecOut,
    AiProviderModelsRequest,
    AiProviderSaveRequest,
    AiProviderTestRequest,
    AiProviderTestVO,
    AiProviderVO,
)
from app.common.response import BusinessException, ErrorCode

logger = logging.getLogger("record.ai.provider")

TEST_MAX_TOKENS = 64
TEST_TIMEOUT_SECONDS = 15.0
_TEST_SYSTEM = "你是连通性测试助手，收到任何消息都只回复：OK"

# 本期支持的协议（对齐 gateway 实现）
SUPPORTED_PROTOCOLS = (DEFAULT_PROTOCOL, PROTOCOL_ANTHROPIC)

Row = dict[str, Any]


class AiProviderService:
    def __init__(
        self,
        session_factory: Callable[[], Any],
        registry: AiProviderRegistry,
        gateway: AiGateway,
    ) -> None:
        self._session_factory = session_factory
        self._registry = registry
        self._gateway = gateway

    # ── 列表（用户级 + 系统级）──
    def list_providers(self, user_id: int) -> list[AiProviderVO]:
        result: list[AiProviderVO] = []
        for row in self._select_user_rows(user_id):
            result.append(self._to_vo(row, SCOPE_USER))
        for row in self._select_system_rows():
            result.append(self._to_vo(row, SCOPE_SYSTEM))
        return result

    # ── 新建/编辑 ──
    def save(self, user_id: int, request: AiProviderSaveRequest) -> AiProviderVO:
        protocol = self._normalize_protocol(request.protocol)
        is_create = request.id is None

        if is_create:
            if not (request.api_key and request.api_key.strip()):
                raise BusinessException(ErrorCode.BAD_REQUEST, "API Key 不能为空")
        else:
            entity = self._select_user_row_by_id(request.id)
            if entity is None or entity["user_id"] != user_id:
                raise BusinessException(ErrorCode.NOT_FOUND, "绑定不存在")

        self._ensure_name_unique(user_id, request.name, request.id)

        now = time.strftime("%Y-%m-%d %H:%M:%S")
        cipher = crypto.encrypt(request.api_key) if request.api_key and request.api_key.strip() else None
        key_hint = crypto.hint(request.api_key) if request.api_key and request.api_key.strip() else None

        if is_create:
            existing = self._count_user_rows(user_id)
            is_default = 1 if (existing == 0 or bool(request.is_default)) else 0
            sql = text(
                "INSERT INTO biz_ai_provider "
                "(user_id, name, protocol, base_url, api_key_cipher, key_hint, chat_model, "
                "embedding_model, embedding_dimensions, models_json, headers_json, is_default, "
                "created_at, updated_at, created_by, updated_by) "
                "VALUES (:uid, :name, :protocol, :base_url, :cipher, :hint, :chat, "
                ":emb, :dims, :models, :headers, :is_default, :now, :now, :uid, :uid)"
            )
            params: dict[str, Any] = {
                "uid": user_id,
                "name": request.name.strip(),
                "protocol": protocol,
                "base_url": request.base_url.strip(),
                "cipher": cipher,
                "hint": key_hint,
                "chat": self._trim_to_null(request.chat_model),
                "emb": self._trim_to_null(request.embedding_model),
                "dims": request.embedding_dimensions,
                "models": self._to_json(request.models),
                "headers": self._to_json(request.headers),
                "is_default": is_default,
                "now": now,
            }
            with self._session_factory() as session, session.begin():
                cursor = session.execute(sql, params)
                new_id = int(cursor.lastrowid)
            self._clear_other_defaults(user_id, new_id) if is_default else None
            self._registry.invalidate(user_id)
            row = self._select_user_row_by_id(new_id)
            if row is None:
                raise BusinessException(ErrorCode.SYSTEM_ERROR, "绑定创建后读取失败")
            return self._to_vo(row, SCOPE_USER)

        # 编辑：apiKey 留空沿用旧 Key
        sets: list[str] = [
            "name=:name", "protocol=:protocol", "base_url=:base_url",
            "chat_model=:chat", "embedding_model=:emb", "embedding_dimensions=:dims",
            "models_json=:models", "headers_json=:headers", "updated_at=:now", "updated_by=:uid",
        ]
        params = {
            "id": request.id,
            "name": request.name.strip(),
            "protocol": protocol,
            "base_url": request.base_url.strip(),
            "chat": self._trim_to_null(request.chat_model),
            "emb": self._trim_to_null(request.embedding_model),
            "dims": request.embedding_dimensions,
            "models": self._to_json(request.models),
            "headers": self._to_json(request.headers),
            "now": now,
            "uid": user_id,
        }
        if cipher is not None:
            sets.append("api_key_cipher=:cipher")
            sets.append("key_hint=:hint")
            params["cipher"] = cipher
            params["hint"] = key_hint
        if request.is_default:
            sets.append("is_default=1")
        params["sets"] = None  # placeholder to keep ordering clear
        update_sql = text(f"UPDATE biz_ai_provider SET {', '.join(sets)} WHERE id=:id AND user_id=:uid")
        params.pop("sets", None)
        # 非创建分支 id 必非空（is_create=False 已保证），显式断言帮 mypy 收窄
        assert request.id is not None, "编辑分支 request.id 不能为空"
        edit_id = int(request.id)
        with self._session_factory() as session, session.begin():
            session.execute(update_sql, params)
        if request.is_default:
            self._clear_other_defaults(user_id, edit_id)
        self._registry.invalidate(user_id)
        row = self._select_user_row_by_id(edit_id)
        if row is None:
            raise BusinessException(ErrorCode.SYSTEM_ERROR, "绑定更新后读取失败")
        return self._to_vo(row, SCOPE_USER)

    # ── 删除 ──
    def delete(self, user_id: int, provider_id: int) -> None:
        entity = self._select_user_row_by_id(provider_id)
        if entity is None or entity["user_id"] != user_id:
            raise BusinessException(ErrorCode.NOT_FOUND, "绑定不存在")
        with self._session_factory() as session, session.begin():
            session.execute(
                text("DELETE FROM biz_ai_provider WHERE id=:id AND user_id=:uid"),
                {"id": provider_id, "uid": user_id},
            )
        if bool(entity.get("is_default")):
            next_row = self._select_first_user_row(user_id)
            if next_row is not None:
                with self._session_factory() as session, session.begin():
                    session.execute(
                        text("UPDATE biz_ai_provider SET is_default=1 WHERE id=:id AND user_id=:uid"),
                        {"id": next_row["id"], "uid": user_id},
                    )
        self._registry.invalidate(user_id)

    # ── 设为默认 ──
    def set_default(self, user_id: int, provider_id: int) -> None:
        entity = self._select_user_row_by_id(provider_id)
        if entity is None or entity["user_id"] != user_id:
            raise BusinessException(ErrorCode.NOT_FOUND, "绑定不存在")
        self._clear_other_defaults(user_id, provider_id)
        with self._session_factory() as session, session.begin():
            session.execute(
                text("UPDATE biz_ai_provider SET is_default=1 WHERE id=:id AND user_id=:uid"),
                {"id": provider_id, "uid": user_id},
            )
        self._registry.invalidate(user_id)

    # ── 连通性测试 ──
    def test(self, user_id: int, request: AiProviderTestRequest) -> AiProviderTestVO:
        start = time.monotonic()

        def fail(model: str | None, error: str) -> AiProviderTestVO:
            return AiProviderTestVO(
                ok=False, latency_ms=self._elapsed_ms(start), model=model,
                reply=None, error=self._short(error),
            )

        provider: ResolvedAiProvider
        if request.provider_id is not None:
            provider = self._registry.resolve_chat_provider(user_id, request.provider_id)
            model = provider.effective_chat_model(request.model)
            if not model:
                return fail(None, "该绑定未配置默认聊天模型，请在表单中填写 model")
        else:
            if (not request.base_url or not request.base_url.strip()
                    or not request.api_key or not request.api_key.strip()):
                return fail(None, "草稿测试需要 baseUrl、apiKey、chatModel 三个参数")
            draft_chat = request.chat_model or request.model
            if not draft_chat or not draft_chat.strip():
                return fail(None, "草稿测试需要 baseUrl、apiKey、chatModel 三个参数")
            protocol = self._normalize_protocol(request.protocol)
            provider = ResolvedAiProvider(
                id=0, scope="DRAFT", name="draft", protocol=protocol,
                base_url=request.base_url.strip(), api_key=request.api_key,
                chat_model=draft_chat.strip(), embedding_model=None,
                embedding_dimensions=None, models=[], headers={},
                is_default=False, config_fingerprint=str(time.monotonic_ns()),
            )
            model = provider.effective_chat_model(request.model)

        if not model:
            return fail(None, "该绑定未配置默认聊天模型，请在表单中填写 model")
        try:
            reply = self._gateway.test_chat(provider, model, _TEST_SYSTEM, "ping")
            return AiProviderTestVO(
                ok=True, latency_ms=self._elapsed_ms(start), model=model,
                reply=(reply or "").strip(), error=None,
            )
        except BusinessException as exc:
            return fail(model, exc.message)
        except Exception as exc:  # noqa: BLE001 - 测试失败只返回错误串
            logger.info("供应商测试异常：%s", exc)
            return fail(model, exc.__class__.__name__)

    # ── 拉取厂商可用模型（用户级 + 系统级共用；草稿或已存均可）──
    def list_models(self, user_id: int, request: AiProviderModelsRequest) -> list[AiModelOptionVO]:
        """按协议调厂商 /models，返回可选模型下拉项。provider_id 传则用已存配置，否则用草稿。

        user_id：用户级已存 provider 的归属（系统级/草稿忽略此值）。
        """
        provider = self._resolve_for_models(user_id, request)
        options = self._gateway.list_models(provider)
        return [AiModelOptionVO(id=opt["id"], name=opt["name"]) for opt in options]

    def _resolve_for_models(
        self, user_id: int, request: AiProviderModelsRequest
    ) -> ResolvedAiProvider:
        if request.provider_id is not None:
            # 先按用户级找，再回落系统级（与 registry 解析优先级一致）
            for row in self._registry.resolve_all_for_owner(user_id):
                if row.id == request.provider_id:
                    return row
            raise BusinessException(ErrorCode.NOT_FOUND, "模型供应商不存在或不可用")
        protocol = self._normalize_protocol(request.protocol)
        base_url = (request.base_url or "").strip()
        api_key = (request.api_key or "").strip()
        if not base_url or not api_key:
            raise BusinessException(ErrorCode.BAD_REQUEST, "拉取模型列表需要 baseUrl 与 apiKey")
        return ResolvedAiProvider(
            id=0, scope="DRAFT", name="draft", protocol=protocol,
            base_url=base_url, api_key=api_key,
            chat_model="", embedding_model=None, embedding_dimensions=None,
            models=[], headers={}, is_default=False,
            config_fingerprint=str(time.monotonic_ns()),
        )

    # ── 系统级内置供应商（admin 维护，全局兜底）──
    def list_system(self) -> list[AiProviderVO]:
        return [self._to_vo(row, SCOPE_SYSTEM) for row in self._select_system_rows()]

    def save_system(self, request: AiProviderSaveRequest) -> AiProviderVO:
        protocol = self._normalize_protocol(request.protocol)
        is_create = request.id is None
        if is_create and not (request.api_key and request.api_key.strip()):
            raise BusinessException(ErrorCode.BAD_REQUEST, "API Key 不能为空")
        if not is_create:
            entity = self._select_system_row_by_id(request.id)
            if entity is None:
                raise BusinessException(ErrorCode.NOT_FOUND, "系统供应商不存在")
        now = time.strftime("%Y-%m-%d %H:%M:%S")
        cipher = crypto.encrypt(request.api_key) if request.api_key and request.api_key.strip() else None
        key_hint = crypto.hint(request.api_key) if request.api_key and request.api_key.strip() else None
        # enabled 是独立的启用开关（admin 表单），不能从 isDefault 推导
        enabled = 1 if request.enabled is not False else 0

        if is_create:
            sql = text(
                "INSERT INTO biz_ai_provider "
                "(user_id, name, protocol, base_url, api_key_cipher, key_hint, chat_model, "
                "embedding_model, embedding_dimensions, models_json, headers_json, enabled, "
                "is_default, created_at, updated_at) "
                "VALUES (0, :name, :protocol, :base_url, :cipher, :hint, :chat, "
                ":emb, :dims, :models, :headers, :enabled, 0, :now, :now)"
            )
            params: dict[str, Any] = self._system_params(request, protocol, cipher, key_hint, enabled, now)
            with self._session_factory() as session, session.begin():
                cursor = session.execute(sql, params)
                new_id = int(cursor.lastrowid)
        else:
            assert request.id is not None, "编辑分支 request.id 不能为空"
            edit_id = int(request.id)
            sets = [
                "name=:name", "protocol=:protocol", "base_url=:base_url",
                "chat_model=:chat", "embedding_model=:emb", "embedding_dimensions=:dims",
                "models_json=:models", "headers_json=:headers", "enabled=:enabled", "updated_at=:now",
            ]
            params = self._system_params(request, protocol, cipher, key_hint, enabled, now)
            params["id"] = edit_id
            if cipher is not None:
                sets.append("api_key_cipher=:cipher")
                sets.append("key_hint=:hint")
            with self._session_factory() as session, session.begin():
                session.execute(
                    text(f"UPDATE biz_ai_provider SET {', '.join(sets)} WHERE id=:id AND user_id=0"),
                    params,
                )
            new_id = edit_id
        if request.is_default:
            self._clear_other_system_defaults(new_id)
            with self._session_factory() as session, session.begin():
                session.execute(
                    text("UPDATE biz_ai_provider SET is_default=1 WHERE id=:id AND user_id=0"),
                    {"id": new_id},
                )
        self._registry.invalidate()
        row = self._select_system_row_by_id(new_id)
        if row is None:
            raise BusinessException(ErrorCode.SYSTEM_ERROR, "系统供应商保存后读取失败")
        return self._to_vo(row, SCOPE_SYSTEM)

    def delete_system(self, provider_id: int) -> None:
        entity = self._select_system_row_by_id(provider_id)
        if entity is None:
            raise BusinessException(ErrorCode.NOT_FOUND, "系统供应商不存在")
        with self._session_factory() as session, session.begin():
            session.execute(text("DELETE FROM biz_ai_provider WHERE id=:id AND user_id=0"), {"id": provider_id})
        self._registry.invalidate()

    def set_system_default(self, provider_id: int) -> None:
        entity = self._select_system_row_by_id(provider_id)
        if entity is None:
            raise BusinessException(ErrorCode.NOT_FOUND, "系统供应商不存在")
        self._clear_other_system_defaults(provider_id)
        with self._session_factory() as session, session.begin():
            session.execute(
                text("UPDATE biz_ai_provider SET is_default=1 WHERE id=:id AND user_id=0"),
                {"id": provider_id},
            )
        self._registry.invalidate()

    @staticmethod
    def _system_params(
        request: AiProviderSaveRequest, protocol: str, cipher: str | None,
        key_hint: str | None, enabled: int, now: str,
    ) -> dict[str, Any]:
        return {
            "name": request.name.strip(), "protocol": protocol,
            "base_url": request.base_url.strip(), "cipher": cipher, "hint": key_hint,
            "chat": request.chat_model.strip() if request.chat_model else None,
            "emb": request.embedding_model.strip() if request.embedding_model else None,
            "dims": request.embedding_dimensions,
            "models": json.dumps([m.model_dump(by_alias=True) for m in request.models], ensure_ascii=False)
            if request.models else None,
            "headers": json.dumps(request.headers, ensure_ascii=False) if request.headers else None,
            "enabled": enabled, "now": now,
        }

    def _clear_other_system_defaults(self, keep_id: int) -> None:
        with self._session_factory() as session, session.begin():
            session.execute(
                text("UPDATE biz_ai_provider SET is_default=0 WHERE user_id=0 AND is_default=1 AND id<>:kid"),
                {"kid": keep_id},
            )

    def _select_system_row_by_id(self, provider_id: int | None) -> Row | None:
        if provider_id is None:
            return None
        sql = text("SELECT * FROM biz_ai_provider WHERE id=:id AND user_id=0")
        with self._session_factory() as session:
            row = session.execute(sql, {"id": provider_id}).mappings().first()
            return dict(row) if row else None

    # ── 内部查询 ──
    def _select_user_rows(self, user_id: int) -> list[Row]:
        sql = text(
            "SELECT * FROM biz_ai_provider WHERE user_id=:uid AND enabled=1 "
            "ORDER BY is_default DESC, id ASC"
        )
        with self._session_factory() as session:
            return [dict(r) for r in session.execute(sql, {"uid": user_id}).mappings()]

    def _select_system_rows(self) -> list[Row]:
        sql = text("SELECT * FROM biz_ai_provider WHERE user_id=0 AND enabled=1 ORDER BY is_default DESC, id ASC")
        with self._session_factory() as session:
            return [dict(r) for r in session.execute(sql).mappings()]

    def _select_user_row_by_id(self, provider_id: int | None) -> Row | None:
        if provider_id is None:
            return None
        sql = text("SELECT * FROM biz_ai_provider WHERE id=:id AND user_id > 0")
        with self._session_factory() as session:
            row = session.execute(sql, {"id": provider_id}).mappings().first()
            return dict(row) if row else None

    def _select_first_user_row(self, user_id: int) -> Row | None:
        sql = text(
            "SELECT * FROM biz_ai_provider WHERE user_id=:uid ORDER BY id ASC LIMIT 1"
        )
        with self._session_factory() as session:
            row = session.execute(sql, {"uid": user_id}).mappings().first()
            return dict(row) if row else None

    def _count_user_rows(self, user_id: int) -> int:
        sql = text("SELECT COUNT(*) FROM biz_ai_provider WHERE user_id=:uid")
        with self._session_factory() as session:
            return int(session.execute(sql, {"uid": user_id}).scalar_one())

    def _ensure_name_unique(self, user_id: int, name: str, exclude_id: int | None) -> None:
        sql = text(
            "SELECT COUNT(*) FROM biz_ai_provider "
            "WHERE user_id=:uid AND name=:name AND id<>:eid"
        )
        with self._session_factory() as session:
            count = int(session.execute(sql, {"uid": user_id, "name": name.strip(), "eid": exclude_id}).scalar_one())
        if count > 0:
            raise BusinessException(ErrorCode.BAD_REQUEST, f"已存在同名绑定：{name}")

    def _clear_other_defaults(self, user_id: int, keep_id: int) -> None:
        sql = text(
            "UPDATE biz_ai_provider SET is_default=0 "
            "WHERE user_id=:uid AND is_default=1 AND id<>:kid"
        )
        with self._session_factory() as session, session.begin():
            session.execute(sql, {"uid": user_id, "kid": keep_id})

    # ── 行 -> VO ──
    def _to_vo(self, row: Row, scope: str) -> AiProviderVO:
        protocol = (row.get("protocol") or "").strip() or DEFAULT_PROTOCOL
        cipher = row.get("api_key_cipher") or ""
        models_json = row.get("models_json") or ""
        return AiProviderVO(
            id=int(row["id"]),
            scope=scope,
            name=str(row.get("name", "")),
            protocol=protocol,
            base_url=str(row.get("base_url", "")),
            key_hint=row.get("key_hint"),
            has_key=bool(cipher),
            chat_model=row.get("chat_model"),
            embedding_model=row.get("embedding_model"),
            embedding_dimensions=row.get("embedding_dimensions"),
            models=self._parse_models(models_json),
            headers=self._parse_headers(row.get("headers_json") or ""),
            is_default=bool(row.get("is_default")),
            # 用户级表无 enabled 列 -> 默认启用；系统级读实际值
            enabled=bool(row.get("enabled", 1)) if "enabled" in row else True,
        )

    # ── 工具 ──
    def _normalize_protocol(self, protocol: str | None) -> str:
        value = (protocol or "").strip() or DEFAULT_PROTOCOL
        supported = list(SUPPORTED_PROTOCOLS)
        if value not in supported:
            raise BusinessException(
                ErrorCode.BAD_REQUEST,
                f"不支持的协议：{value}（当前支持 {supported}）",
            )
        return value

    @staticmethod
    def _to_json(value: Any) -> str | None:
        if value is None:
            return None
        try:
            return json.dumps(value, ensure_ascii=False)
        except (TypeError, ValueError) as exc:
            raise BusinessException(ErrorCode.BAD_REQUEST, f"配置序列化失败：{exc}") from exc

    @staticmethod
    def _parse_models(raw: str) -> list[AiModelSpecOut]:
        if not raw:
            return []
        try:
            data = json.loads(raw)
        except json.JSONDecodeError:
            return []
        if not isinstance(data, list):
            return []
        return [AiModelSpecOut.model_validate(item) for item in data if isinstance(item, dict)]

    @staticmethod
    def _parse_headers(raw: str) -> dict[str, str]:
        if not raw:
            return {}
        try:
            data = json.loads(raw)
        except json.JSONDecodeError:
            return {}
        return {str(k): str(v) for k, v in data.items()} if isinstance(data, dict) else {}

    @staticmethod
    def _trim_to_null(value: str | None) -> str | None:
        if value and value.strip():
            return value.strip()
        return None

    @staticmethod
    def _elapsed_ms(start: float) -> int:
        return int((time.monotonic() - start) * 1000)

    @staticmethod
    def _short(message: str | None) -> str:
        if not message:
            return "未知错误"
        return message[:500]


# 模块级单例
_service: AiProviderService | None = None


def get_provider_service() -> AiProviderService:
    if _service is None:
        raise BusinessException(ErrorCode.SYSTEM_ERROR, "供应商管理服务未初始化")
    return _service


def init_provider_service(
    session_factory: Callable[[], Any],
    registry: AiProviderRegistry,
    gateway: AiGateway,
) -> AiProviderService:
    global _service
    _service = AiProviderService(session_factory, registry, gateway)
    return _service