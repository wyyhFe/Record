"""Java 业务域只读内部接口客户端 —— agent 跨域读取账单数据的唯一通道。

边界规则：账单（ledger_*）表归 Java 写；agent 不直插 Java 表，改调 Java 的
`/api/internal/ledger/**` 只读接口（X-Internal-Token 共享令牌鉴权）。
这是第一条真正的跨域链路，为未来「导入 agent」回写账单定下模式：谁的数据谁写。

Java 侧接口：
- GET /api/internal/ledger/range-entries?userId&bookId&startDate&endDate&limit
    → ApiResponse<List<LedgerEntryVO>>
- GET /api/internal/ledger/book?userId&bookId → ApiResponse<LedgerBookVO>

LedgerType 序列化为 int code（1=INCOME 2=EXPENSE，@JsonValue），Python 侧还原成字符串语义。
"""

from __future__ import annotations

import logging
from dataclasses import dataclass
from datetime import date

import httpx

from app.common.response import BusinessException, ErrorCode
from app.config import settings

logger = logging.getLogger("record.ai.ledger")

_TYPE_BY_CODE = {1: "INCOME", 2: "EXPENSE"}


@dataclass(frozen=True)
class LedgerEntry:
    id: int
    book_id: int | None
    type: str | None  # INCOME / EXPENSE
    amount: float  # BigDecimal → float（分析场景不追求高精度，展示用）
    entry_date: str | None
    remark: str | None
    tags: list[str]  # 分类名列表（已抽 name，空则由调用方兜底「未分类」）


@dataclass(frozen=True)
class LedgerBook:
    id: int
    name: str | None


class LedgerClient:
    """调用 Java 内部只读接口，拉取账单原始数据（不缓存——账单实时性强）。"""

    def __init__(self, base_url: str, internal_token: str, timeout: float = 15.0) -> None:
        self._base_url = base_url.rstrip("/")
        self._internal_token = internal_token
        self._timeout = timeout

    def range_entries(
        self,
        user_id: int,
        book_id: int | None,
        start_date: date,
        end_date: date,
        limit: int | None,
    ) -> list[LedgerEntry]:
        """拉取区间账单明细。空数据返回 []。内部接口鉴权失败/异常统一抛 BusinessException。"""
        params: dict[str, str | int] = {
            "userId": user_id,
            "startDate": start_date.isoformat(),
            "endDate": end_date.isoformat(),
        }
        if book_id is not None:
            params["bookId"] = book_id
        if limit is not None:
            params["limit"] = limit
        data = self._get("/internal/ledger/range-entries", params)
        if not isinstance(data, list):
            raise BusinessException(ErrorCode.SYSTEM_ERROR, "账单内部接口响应格式异常")
        entries: list[LedgerEntry] = []
        for raw in data:
            if not isinstance(raw, dict):
                continue
            entries.append(
                LedgerEntry(
                    id=int(raw.get("id") or 0),
                    book_id=int(raw["bookId"]) if raw.get("bookId") is not None else None,
                    type=_resolve_type(raw.get("type")),
                    amount=_resolve_amount(raw.get("amount")),
                    entry_date=raw.get("entryDate"),
                    remark=raw.get("remark"),
                    tags=_resolve_tags(raw.get("tags")),
                )
            )
        return entries

    def find_book(self, user_id: int, book_id: int) -> LedgerBook:
        """拉取账本基础信息（name 等）。查不到抛 NOT_FOUND。"""
        data = self._get("/internal/ledger/book", {"userId": user_id, "bookId": book_id})
        if not isinstance(data, dict):
            raise BusinessException(ErrorCode.NOT_FOUND, "账本不存在")
        return LedgerBook(
            id=int(data.get("id") or 0),
            name=data.get("name"),
        )

    # ── HTTP ──
    def _get(self, path: str, params: dict[str, str | int]) -> object:
        if not self._internal_token:
            # 未配置 INTERNAL_TOKEN：跨域链路无法鉴权，直接失败（与 Java 拦截器口径一致）
            raise BusinessException(
                ErrorCode.SYSTEM_ERROR,
                "跨域账单接口未启用（未配置 INTERNAL_TOKEN）",
            )
        headers = {"X-Internal-Token": self._internal_token, "Accept": "application/json"}
        url = f"{self._base_url}{path}"
        try:
            with httpx.Client(headers=headers, timeout=self._timeout) as client:
                response = client.get(url, params=params)
        except httpx.HTTPError as exc:
            logger.error("调用 Java 内部接口失败：%s %s → %s", url, params, exc)
            raise BusinessException(ErrorCode.SYSTEM_ERROR, "账单服务暂时不可用，请稍后重试") from exc
        if response.status_code == 401:
            raise BusinessException(ErrorCode.SYSTEM_ERROR, "跨域账单接口鉴权失败")
        if response.status_code >= 400:
            logger.error("Java 内部接口返回 %s：%s %s", response.status_code, url, response.text[:300])
            raise BusinessException(ErrorCode.SYSTEM_ERROR, "账单服务返回异常，请稍后重试")
        try:
            envelope: object = response.json()
        except ValueError as exc:
            raise BusinessException(ErrorCode.SYSTEM_ERROR, "账单内部接口响应解析失败") from exc
        return _unwrap(envelope)


def _unwrap(envelope: object) -> object:
    """Java ApiResponse 信封 {code,message,data} → 取 data；非 0 code 抛错。"""
    if not isinstance(envelope, dict):
        return envelope
    code = envelope.get("code")
    if code not in (None, 0):
        message = envelope.get("message") or "账单服务返回错误"
        raise BusinessException(ErrorCode.SYSTEM_ERROR, str(message))
    return envelope.get("data")


def _resolve_type(raw: object) -> str | None:
    """LedgerType JSON int code → INCOME/EXPENSE；已是字符串则原样返回。"""
    if isinstance(raw, bool):
        return None
    if isinstance(raw, int):
        return _TYPE_BY_CODE.get(raw)
    if isinstance(raw, str) and raw:
        return raw
    return None


def _resolve_amount(raw: object) -> float:
    if isinstance(raw, (int, float)):
        return float(raw)
    if isinstance(raw, str):
        try:
            return float(raw)
        except ValueError:
            return 0.0
    return 0.0


def _resolve_tags(raw: object) -> list[str]:
    if not isinstance(raw, list):
        return []
    names: list[str] = []
    for item in raw:
        if isinstance(item, dict):
            name = item.get("name")
            if isinstance(name, str) and name:
                names.append(name)
        elif isinstance(item, str) and item:
            names.append(item)
    return names


_client: LedgerClient | None = None


def get_ledger_client() -> LedgerClient:
    if _client is None:
        raise BusinessException(ErrorCode.SYSTEM_ERROR, "账单客户端未初始化")
    return _client


def init_ledger_client() -> LedgerClient:
    global _client
    _client = LedgerClient(settings.java_internal_base_url, settings.internal_token)
    return _client
