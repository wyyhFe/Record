"""生活周报/月报请求与响应 DTO。

约定：
- 入参 `period` = week / month / custom；week/month 由服务端按自然周/自然月推算窗口，
  custom 必须显式给 startDate + endDate。
- 出参统一 camelCase（对齐前端与 Java 侧的 JSON 风格）。
"""

from __future__ import annotations

from datetime import date, datetime
from typing import Literal

from pydantic import BaseModel, ConfigDict, Field


class LifeReportRequest(BaseModel):
    """生成报告入参。"""

    model_config = ConfigDict(populate_by_name=True)

    period: Literal["week", "month", "custom"] = "week"
    start_date: date | None = Field(default=None, alias="startDate")
    end_date: date | None = Field(default=None, alias="endDate")
    provider_id: int | None = Field(default=None, alias="providerId")
    model: str | None = None


class LifeReportResponse(BaseModel):
    """生成结果（也是历史详情结构）。"""

    model_config = ConfigDict(populate_by_name=True)

    id: str | None = None
    period: str
    start_date: str = Field(alias="startDate")
    end_date: str = Field(alias="endDate")
    title: str
    summary: str
    highlights: list[str] = []
    mood_trend: str | None = Field(default=None, alias="moodTrend")
    spending_insight: str | None = Field(default=None, alias="spendingInsight")
    checkin_insight: str | None = Field(default=None, alias="checkinInsight")
    next_advice: str | None = Field(default=None, alias="nextAdvice")
    diary_count: int = Field(default=0, alias="diaryCount")
    checkin_count: int = Field(default=0, alias="checkinCount")
    memorial_count: int = Field(default=0, alias="memorialCount")
    provider: str | None = None
    model: str | None = None
    created_at: str | None = Field(default=None, alias="createdAt")


class LifeReportHistoryItem(BaseModel):
    """历史列表项（不含全文）。"""

    model_config = ConfigDict(populate_by_name=True)

    id: str
    period: str
    start_date: str = Field(alias="startDate")
    end_date: str = Field(alias="endDate")
    title: str
    summary: str
    created_at: str | None = Field(default=None, alias="createdAt")


def to_iso(value: date | datetime | None) -> str | None:
    if value is None:
        return None
    return value.isoformat()
