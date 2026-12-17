"""Java 内部只读接口客户端：周报/月报的数据源（日记 / 打卡 / 纪念日）。

边界：业务数据归 Java，agent 只读；鉴权走 X-Internal-Token（与 Java internal 同一套鉴权）。

Java 侧接口（apps/server/.../internal/InternalReportController）：
- GET /api/internal/report/diaries?userId&startDate&endDate&limit
- GET /api/internal/report/checkins?userId&startDate&endDate
- GET /api/internal/report/memorials?userId&days
"""

from __future__ import annotations

import logging
from dataclasses import dataclass, field
from datetime import date
from typing import Any

import httpx

from app.core.common.response import BusinessException, ErrorCode
from app.core.config import settings

logger = logging.getLogger("record.ai.report")


@dataclass(frozen=True)
class DiarySummary:
    title: str | None
    summary: str | None
    record_date: str | None
    mood: str | None
    weather: str | None


@dataclass(frozen=True)
class CheckinStat:
    task_name: str | None
    completed_days: int
    total_days: int
    completion_rate: float


@dataclass(frozen=True)
class MemorialUpcoming:
    title: str | None
    memorial_date: str | None
    days_until: int


@dataclass
class ReportData:
    diaries: list[DiarySummary] = field(default_factory=list)
    checkins: list[CheckinStat] = field(default_factory=list)
    memorials: list[MemorialUpcoming] = field(default_factory=list)


class ReportClient:
    """读取 Java 侧的周报原始数据（不缓存——周报是低频实时聚合）。"""

    def __init__(self, base_url: str, internal_token: str, timeout: float = 15.0) -> None:
        self._base_url = base_url.rstrip("/")
        self._internal_token = internal_token
        self._timeout = timeout

    def collect(self, user_id: int, start_date: date, end_date: date, memorial_days: int = 30) -> ReportData:
        """一次性拉齐三类数据；任一失败向上抛，由 service 决定是否降级。"""
        return ReportData(
            diaries=self.fetch_diaries(user_id, start_date, end_date),
            checkins=self.fetch_checkins(user_id, start_date, end_date),
            memorials=self.fetch_memorials(user_id, memorial_days),
        )

    def fetch_diaries(
        self, user_id: int, start_date: date, end_date: date, limit: int | None = None
    ) -> list[DiarySummary]:
        params: dict[str, str | int] = {
            "userId": user_id,
            "startDate": start_date.isoformat(),
            "endDate": end_date.isoformat(),
        }
        if limit is not None:
            params["limit"] = limit
        rows = self._get_list("/internal/report/diaries", params)
        return [_parse_diary(item) for item in rows]

    def fetch_checkins(self, user_id: int, start_date: date, end_date: date) -> list[CheckinStat]:
        rows = self._get_list(
            "/internal/report/checkins",
            {"userId": user_id, "startDate": start_date.isoformat(), "endDate": end_date.isoformat()},
        )
        return [_parse_checkin(item) for item in rows]

    def fetch_memorials(self, user_id: int, days: int = 30) -> list[MemorialUpcoming]:
        rows = self._get_list("/internal/report/memorials", {"userId": user_id, "days": days})
        return [_parse_memorial(item) for item in rows]

    # ── HTTP ──
    def _get_list(self, path: str, params: dict[str, str | int]) -> list[dict[str, Any]]:
        if not self._internal_token:
            raise BusinessException(
                ErrorCode.SYSTEM_ERROR,
                "跨域报表接口未启用（未配置 INTERNAL_TOKEN）",
            )
        headers = {"X-Internal-Token": self._internal_token, "Accept": "application/json"}
        url = f"{self._base_url}{path}"
        try:
            with httpx.Client(headers=headers, timeout=self._timeout) as client:
                response = client.get(url, params=params)
        except httpx.HTTPError as exc:
            logger.error("调用 Java 内部报表接口失败：%s %s → %s", url, params, exc)
            raise BusinessException(ErrorCode.SYSTEM_ERROR, "生活数据服务暂时不可用，请稍后重试") from exc
        if response.status_code == 401:
            raise BusinessException(ErrorCode.SYSTEM_ERROR, "跨域报表接口鉴权失败")
        if response.status_code >= 400:
            logger.error("Java 内部接口返回 %s：%s %s", response.status_code, url, response.text[:300])
            raise BusinessException(ErrorCode.SYSTEM_ERROR, "生活数据服务返回异常，请稍后重试")
        try:
            envelope: object = response.json()
        except ValueError as exc:
            raise BusinessException(ErrorCode.SYSTEM_ERROR, "报表内部接口响应解析失败") from exc

        data = _unwrap(envelope)
        if not isinstance(data, list):
            return []
        return [item for item in data if isinstance(item, dict)]


def _unwrap(envelope: object) -> object:
    """Java ApiResponse 信封 {code,message,data} → 取 data；非 0 code 抛错。"""
    if not isinstance(envelope, dict):
        return envelope
    code = envelope.get("code")
    if code not in (None, 0):
        message = envelope.get("message") or "报表服务返回错误"
        raise BusinessException(ErrorCode.SYSTEM_ERROR, str(message))
    return envelope.get("data")


def _text(raw: object) -> str | None:
    return raw if isinstance(raw, str) and raw.strip() else None


def _int(raw: object) -> int:
    if isinstance(raw, bool):
        return 0
    if isinstance(raw, (int, float)):
        return int(raw)
    return 0


def _float(raw: object) -> float:
    if isinstance(raw, bool):
        return 0.0
    if isinstance(raw, (int, float)):
        return float(raw)
    return 0.0


def _parse_diary(item: dict[str, Any]) -> DiarySummary:
    return DiarySummary(
        title=_text(item.get("title")),
        summary=_text(item.get("summary")),
        record_date=_text(item.get("recordDate")),
        mood=_text(item.get("mood")),
        weather=_text(item.get("weather")),
    )


def _parse_checkin(item: dict[str, Any]) -> CheckinStat:
    return CheckinStat(
        task_name=_text(item.get("taskName")),
        completed_days=_int(item.get("completedDays")),
        total_days=_int(item.get("totalDays")),
        completion_rate=_float(item.get("completionRate")),
    )


def _parse_memorial(item: dict[str, Any]) -> MemorialUpcoming:
    return MemorialUpcoming(
        title=_text(item.get("title")),
        memorial_date=_text(item.get("memorialDate")),
        days_until=_int(item.get("daysUntil")),
    )


_client: ReportClient | None = None


def get_report_client() -> ReportClient:
    if _client is None:
        raise BusinessException(ErrorCode.SYSTEM_ERROR, "报表客户端未初始化")
    return _client


def init_report_client() -> ReportClient:
    global _client
    _client = ReportClient(settings.java_internal_base_url, settings.internal_token)
    return _client
