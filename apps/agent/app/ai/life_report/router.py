"""生活周报/月报路由 —— /ai/life-report（生成）、/ai/life-report/history、/ai/life-report/{id}。

数据归属：日记/打卡/纪念日走 Java 内部只读接口；AI 报告结论 + 历史归 agent（写 ai 域表）。
JWT 鉴权由 deps.AccountId 注入。
"""

from __future__ import annotations

from typing import Any

from fastapi import APIRouter, Query

from app.ai.life_report.schemas import LifeReportRequest
from app.ai.life_report.service import get_life_report_service
from app.core.common.response import ApiResponse
from app.core.deps import AccountId

router = APIRouter(prefix="/ai", tags=["ai-life-report"])


@router.post("/life-report")
def generate(account_id: AccountId, req: LifeReportRequest) -> dict[str, Any]:
    """生成生活周报/月报（period=week|month|custom）。"""
    response = get_life_report_service().generate(account_id, req)
    return ApiResponse.success(response.model_dump(by_alias=True, mode="json"))


@router.get("/life-report/history")
def history(
    account_id: AccountId,
    current: int = Query(default=1, ge=1),
    size: int = Query(default=10, ge=1, le=50),
) -> dict[str, Any]:
    return ApiResponse.success(get_life_report_service().list_history(account_id, current, size))


@router.get("/life-report/{record_id}")
def detail(account_id: AccountId, record_id: int) -> dict[str, Any]:
    response = get_life_report_service().get_detail(account_id, record_id)
    return ApiResponse.success(response.model_dump(by_alias=True, mode="json"))
