"""账单分析路由 —— 对齐前端 ai.ts 调用的 /ai/bill-analysis + /ai/bill-analysis/history。

数据归属：账单源数据经 Java 内部只读接口拉取；AI 结论 + 历史归 agent（写 ai 域表）。
JWT 鉴权由 deps.AccountId 注入。
"""

from __future__ import annotations

from typing import Any

from fastapi import APIRouter, Query

from app.ai.bill_analysis_schemas import BillAnalysisRequest
from app.ai.bill_analysis_service import get_bill_analysis_service
from app.common.response import ApiResponse
from app.deps import AccountId

router = APIRouter(prefix="/ai", tags=["ai-bill-analysis"])


@router.post("/bill-analysis")
def bill_analysis(account_id: AccountId, req: BillAnalysisRequest) -> dict[str, Any]:
    """前端发 {year,month,bookId?}（或显式区间）→ 返回 BillAnalysisResponse camelCase。"""
    response = get_bill_analysis_service().analyze(account_id, req)
    return ApiResponse.success(response.model_dump(by_alias=True, mode="json"))


@router.get("/bill-analysis/history")
def bill_analysis_history(
    account_id: AccountId,
    current: int = Query(default=1, ge=1),
    size: int = Query(default=10, ge=1, le=100),
) -> dict[str, Any]:
    return ApiResponse.success(get_bill_analysis_service().list_history(account_id, current, size))


@router.get("/bill-analysis/{record_id}")
def bill_analysis_detail(account_id: AccountId, record_id: str) -> dict[str, Any]:
    """按 id 取历史分析详情 → 返回完整 BillAnalysisResponse camelCase。"""
    response = get_bill_analysis_service().get_history_detail(account_id, record_id)
    return ApiResponse.success(response.model_dump(by_alias=True, mode="json"))
