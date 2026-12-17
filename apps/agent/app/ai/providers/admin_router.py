"""系统级内置供应商管理路由（admin 专用）—— 操作 biz_ai_provider（全局兜底）。

全路由要求 AdminId（sys_account.is_admin = 1）。
挂载在 /agent/ai/admin/providers，供 admin 前端经 /agent 代理调用。
"""

from __future__ import annotations

from typing import Any

from fastapi import APIRouter

from app.ai.providers.schemas import (
    AiProviderModelsRequest,
    AiProviderSaveRequest,
    AiProviderTestRequest,
)
from app.ai.providers.service import get_provider_service
from app.core.common.response import ApiResponse
from app.core.deps import AdminId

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
    return ApiResponse.success(svc.list_models(request))


@router.post("/test")
def test_system_provider(request: AiProviderTestRequest, _admin: AdminId) -> dict[str, Any]:
    svc = get_provider_service()
    return ApiResponse.success(svc.test(request))
