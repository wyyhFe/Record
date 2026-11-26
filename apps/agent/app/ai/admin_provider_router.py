"""系统级内置供应商管理路由（admin 专用）—— 操作 biz_ai_provider（全局兜底）。

与用户级 provider_router 区分：本路由全部要求 AdminId（sys_role.name == 'admin'）。
挂载在 /agent/ai/admin/providers，供 admin 前端经 /agent 代理调用。
"""

from __future__ import annotations

from typing import Any

from fastapi import APIRouter

from app.ai.provider_schemas import (
    AiProviderModelsRequest,
    AiProviderSaveRequest,
    AiProviderTestRequest,
)
from app.ai.provider_service import get_provider_service
from app.common.response import ApiResponse
from app.deps import AdminId

router = APIRouter(prefix="/ai/admin/providers", tags=["AI 系统供应商（admin）"])


@router.get("")
def list_system_providers(_admin: AdminId) -> dict[str, Any]:
    svc = get_provider_service()
    return ApiResponse.success(svc.list_system())


@router.post("")
def save_system_provider(request: AiProviderSaveRequest, _admin: AdminId) -> dict[str, Any]:
    svc = get_provider_service()
    return ApiResponse.success(svc.save_system(request))


@router.delete("/{provider_id}")
def delete_system_provider(provider_id: int, _admin: AdminId) -> dict[str, Any]:
    svc = get_provider_service()
    svc.delete_system(provider_id)
    return ApiResponse.success(True)


@router.put("/{provider_id}/default")
def set_system_default(provider_id: int, _admin: AdminId) -> dict[str, Any]:
    svc = get_provider_service()
    svc.set_system_default(provider_id)
    return ApiResponse.success(True)


@router.post("/models")
def list_system_provider_models(request: AiProviderModelsRequest, _admin: AdminId) -> dict[str, Any]:
    svc = get_provider_service()
    # 系统级场景 user_id 传 0（草稿/系统行不依赖 user 归属）
    return ApiResponse.success(svc.list_models(0, request))


@router.post("/test")
def test_system_provider(request: AiProviderTestRequest, _admin: AdminId) -> dict[str, Any]:
    svc = get_provider_service()
    # 系统级场景 user_id 传 0，使 test 可用系统行/草稿
    return ApiResponse.success(svc.test(0, request))
