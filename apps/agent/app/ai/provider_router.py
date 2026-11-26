"""供应商管理路由 —— 对齐 Java AiProviderController（/ai/providers）。"""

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
from app.deps import AccountId

router = APIRouter(prefix="/ai/providers", tags=["AI 模型供应商"])


@router.get("")
def list_providers(account_id: AccountId) -> dict[str, Any]:
    svc = get_provider_service()
    return ApiResponse.success(svc.list_providers(account_id))


@router.post("")
def save_provider(request: AiProviderSaveRequest, account_id: AccountId) -> dict[str, Any]:
    svc = get_provider_service()
    return ApiResponse.success(svc.save(account_id, request))


@router.delete("/{provider_id}")
def delete_provider(provider_id: int, account_id: AccountId) -> dict[str, Any]:
    svc = get_provider_service()
    svc.delete(account_id, provider_id)
    return ApiResponse.success(True)


@router.put("/{provider_id}/default")
def set_default_provider(provider_id: int, account_id: AccountId) -> dict[str, Any]:
    svc = get_provider_service()
    svc.set_default(account_id, provider_id)
    return ApiResponse.success(True)


@router.post("/test")
def test_provider(request: AiProviderTestRequest, account_id: AccountId) -> dict[str, Any]:
    svc = get_provider_service()
    return ApiResponse.success(svc.test(account_id, request))


@router.post("/models")
def list_provider_models(request: AiProviderModelsRequest, account_id: AccountId) -> dict[str, Any]:
    svc = get_provider_service()
    return ApiResponse.success(svc.list_models(account_id, request))