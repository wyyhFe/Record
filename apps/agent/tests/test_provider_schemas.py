"""供应商管理 DTO / 协议校验测试 —— 验证 camelCase alias 与 protocol 归一。"""

from __future__ import annotations

import pytest
from pydantic import ValidationError

from app.ai.provider_schemas import AiProviderSaveRequest, AiProviderTestRequest
from app.ai.provider_service import AiProviderService
from app.common.response import BusinessException


def test_save_request_accepts_camel_case():
    req = AiProviderSaveRequest.model_validate(
        {
            "name": "DeepSeek",
            "baseUrl": "https://api.deepseek.com/v1",
            "apiKey": "sk-xxx",
            "chatModel": "deepseek-chat",
            "isDefault": True,
        }
    )
    assert req.name == "DeepSeek"
    assert req.base_url == "https://api.deepseek.com/v1"
    assert req.api_key == "sk-xxx"
    assert req.chat_model == "deepseek-chat"
    assert req.is_default is True


def test_save_request_requires_name():
    with pytest.raises(ValidationError):
        AiProviderSaveRequest.model_validate({"baseUrl": "https://x/v1", "apiKey": "k"})


def test_test_request_provider_mode():
    req = AiProviderTestRequest.model_validate({"providerId": 3, "model": "m1"})
    assert req.provider_id == 3
    assert req.model == "m1"


def test_test_request_draft_mode():
    req = AiProviderTestRequest.model_validate(
        {"baseUrl": "https://x/v1", "apiKey": "k", "chatModel": "m"}
    )
    assert req.provider_id is None
    assert req.base_url == "https://x/v1"
    assert req.chat_model == "m"


def test_normalize_protocol_default():
    svc = AiProviderService.__new__(AiProviderService)  # 不需要依赖，仅测静态方法
    assert svc._normalize_protocol(None) == "openai-compatible"
    assert svc._normalize_protocol("  ") == "openai-compatible"
    assert svc._normalize_protocol("openai-compatible") == "openai-compatible"


def test_normalize_protocol_rejects_unknown():
    svc = AiProviderService.__new__(AiProviderService)
    # anthropic 已纳入 SUPPORTED_PROTOCOLS；用一个确实未登记的值来测拒绝分支
    with pytest.raises(BusinessException) as exc:
        svc._normalize_protocol("gemini")
    assert "不支持的协议" in exc.value.message


def test_trim_to_null():
    assert AiProviderService._trim_to_null("  x  ") == "x"
    assert AiProviderService._trim_to_null("   ") is None
    assert AiProviderService._trim_to_null(None) is None