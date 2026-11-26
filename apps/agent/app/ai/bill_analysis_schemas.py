"""账单分析请求/响应 DTO —— 对齐 Java BillAnalysisRequest / BillAnalysisResponse / BillAnalysisHistoryVO。

注意请求模型的一个修复：前端实际发送 {year, month, bookId?}（见 apps/web/src/views/ai/bill-analysis），
而 Java BillAnalysisRequest 只声明了 startDate/endDate，导致前端选月份被静默忽略（latent bug）。
Python 侧同时兼容两种入参：
- 传 year+month → 按自然月窗口（优先，修复月份选择器）
- 传 startDate+endDate → 按显式区间
- 都不传 → 默认最近 N 天
"""

from __future__ import annotations

from datetime import date, datetime
from typing import Any

from pydantic import BaseModel, ConfigDict, Field

# ── 请求 ──


class BillAnalysisRequest(BaseModel):
    """账单分析入参。year/month 优先，其次 startDate/endDate。"""

    model_config = ConfigDict(populate_by_name=True)

    year: int | None = None
    month: int | None = None
    start_date: date | None = Field(default=None, alias="startDate")
    end_date: date | None = Field(default=None, alias="endDate")
    book_id: int | None = Field(default=None, alias="bookId")
    limit: int | None = None
    question: str | None = None
    provider_id: int | None = Field(default=None, alias="providerId")
    model: str | None = None


# ── 响应 ──


class CategoryAmountVO(BaseModel):
    model_config = ConfigDict(populate_by_name=True)

    name: str
    amount: float
    ratio: float = 0.0


class EntrySampleVO(BaseModel):
    model_config = ConfigDict(populate_by_name=True)

    entry_date: date | None = Field(default=None, alias="entryDate")
    type: str | None = None
    amount: float
    book_name: str | None = Field(default=None, alias="bookName")
    category: str | None = None
    remark: str | None = None


class BillAnalysisResponse(BaseModel):
    model_config = ConfigDict(populate_by_name=True)

    start_date: date = Field(alias="startDate")
    end_date: date = Field(alias="endDate")
    book_id: int | None = Field(default=None, alias="bookId")
    book_name: str | None = Field(default=None, alias="bookName")
    entry_count: int = Field(default=0, alias="entryCount")
    total_income: float = Field(default=0.0, alias="totalIncome")
    total_expense: float = Field(default=0.0, alias="totalExpense")
    balance: float = 0.0
    expense_categories: list[CategoryAmountVO] = Field(default_factory=list, alias="expenseCategories")
    income_categories: list[CategoryAmountVO] = Field(default_factory=list, alias="incomeCategories")
    samples: list[EntrySampleVO] = Field(default_factory=list)
    summary: str = ""
    observations: list[str] = Field(default_factory=list)
    risks: list[str] = Field(default_factory=list)
    suggestions: list[str] = Field(default_factory=list)
    created_at: datetime | None = Field(default=None, alias="createdAt")


class BillAnalysisHistoryVO(BaseModel):
    model_config = ConfigDict(populate_by_name=True)

    id: str | None = None  # 雪花 ID 字符串形式，避免 JS Number 精度丢失
    created_at: datetime | None = Field(default=None, alias="createdAt")
    start_date: date | None = Field(default=None, alias="startDate")
    end_date: date | None = Field(default=None, alias="endDate")
    book_id: int | None = Field(default=None, alias="bookId")
    book_name: str | None = Field(default=None, alias="bookName")
    entry_count: int = Field(default=0, alias="entryCount")
    summary: str = ""
    question: str | None = None


# ── 内部聚合载体（不直接暴露给前端）──


class AiAnalysisOutput:
    """模型返回的解析结果（对齐 Java AiAnalysisOutput record）。"""

    def __init__(
        self,
        provider: str | None,
        model: str | None,
        summary: str,
        observations: list[str],
        risks: list[str],
        suggestions: list[str],
    ) -> None:
        self.provider = provider
        self.model = model
        self.summary = summary
        self.observations = observations
        self.risks = risks
        self.suggestions = suggestions

    @staticmethod
    def fallback(text: str) -> AiAnalysisOutput:
        return AiAnalysisOutput(None, None, text, [], [], [])


def ok(data: Any) -> dict[str, Any]:
    """占位（与其它模块 ok() 语义一致，实际信封由 ApiResponse.success 包装）。"""
    return {"code": 0, "data": data}
