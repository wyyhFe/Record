"""拍照 OCR 记账路由：图片 URL → 账单意图结构化结果。

链路：前端上传图片到 OSS 拿到 URL → POST /ai/vision/parse-bill {imageUrl}
→ 视觉模型出 JSON → 复用 parse_bill_intent 的出参契约 → 前端渲染确认卡 → 用户确认后走普通 REST 落库。

安全边界：agent 只解析，不写业务库（与 B3 两段式一致）。
"""

from __future__ import annotations

from typing import Any

from fastapi import APIRouter

from app.ai.vision_service import ParseBillVisionRequest, get_vision_service
from app.common.response import ApiResponse
from app.deps import AccountId

router = APIRouter(prefix="/ai/vision", tags=["ai-vision"])


@router.post("/parse-bill")
def parse_bill(account_id: AccountId, req: ParseBillVisionRequest) -> dict[str, Any]:
    """解析账单截图/小票，返回与 parse_bill_intent 同构的结果。"""
    result = get_vision_service().parse_bill(account_id, req)
    return ApiResponse.success(result)
