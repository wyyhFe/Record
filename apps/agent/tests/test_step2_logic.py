"""Step 2 纯逻辑模块单测：crypto / SSE 帧 / 提示词 / DTO / 会话 ID 规范化。"""

from __future__ import annotations

import base64
import hashlib

import pytest
from cryptography.exceptions import InvalidTag
from cryptography.hazmat.primitives.ciphers.aead import AESGCM
from pydantic import ValidationError

from app.ai import crypto, service
from app.ai import prompts_loader as pl
from app.ai.conversation_store import ConversationStore
from app.ai.schemas import AiChatRequest, AiRewriteRequest
from app.common.response import BusinessException, ErrorCode
from app.config import settings

KEK = "unit-test-kek"


# ── crypto ──
def test_encrypt_decrypt_roundtrip() -> None:
    cipher = crypto.encrypt("sk-secret-abc", KEK)
    assert crypto.decrypt(cipher, KEK) == "sk-secret-abc"


def test_encrypt_layout_matches_java() -> None:
    # base64(iv(12) || ciphertext||tag)；解密须还原；并用同 key 手工构造能互解，证明字节兼容。
    cipher = crypto.encrypt("hello", KEK)
    combined = base64.b64decode(cipher)
    assert len(combined) > 12
    key = hashlib.sha256(KEK.encode("utf-8")).digest()
    iv, ct = combined[:12], combined[12:]
    assert AESGCM(key).decrypt(iv, ct, None) == b"hello"


def test_decrypt_rejects_wrong_kek() -> None:
    cipher = crypto.encrypt("hello", KEK)
    with pytest.raises(InvalidTag):
        crypto.decrypt(cipher, "other-kek")


def test_hint_rules() -> None:
    assert crypto.hint("1234567890") == "7890"
    assert crypto.hint("short") is None
    assert crypto.hint(None) is None


def test_missing_kek_raises(monkeypatch: pytest.MonkeyPatch) -> None:
    monkeypatch.delenv(crypto.KEK_ENV, raising=False)
    # _load_kek 在 env 缺失时会兜底读 Settings；CI 的 env 在启动期已被 pydantic-settings
    # 读进 settings，所以要一并清掉，否则删除 os.environ 并不会让它变空
    monkeypatch.setattr(settings, "app_ai_provider_kek", None)
    with pytest.raises(BusinessException) as exc:
        crypto.encrypt("x", None)
    assert exc.value.code == int(ErrorCode.SYSTEM_ERROR)


# ── SSE 帧 ──
def test_format_sse_single_line() -> None:
    assert service.format_sse("message", "hi") == "event: message\ndata: hi\n\n"


def test_format_sse_multiline_data() -> None:
    out = service.format_sse("done", "a\nb")
    assert out == "event: done\ndata: a\ndata: b\n\n"


def test_describe_stream_error_truncates() -> None:
    long = "x" * 300
    msg = service._describe_stream_error(RuntimeError(long))
    assert msg.startswith("AI 服务异常：")
    assert len(msg) < 220
    assert msg.endswith("...")


# ── 提示词 ──
def test_normalize_rewrite_mode_defaults() -> None:
    assert pl.normalize_rewrite_mode(None) == "polish"
    assert pl.normalize_rewrite_mode("garbage") == "polish"
    assert pl.normalize_rewrite_mode("Expand") == "expand"


def test_build_rewrite_prompt_contains_text() -> None:
    prompt = pl.build_rewrite_prompt("原文内容", "polish")
    assert "原文内容" in prompt
    assert "【润写要求】" in prompt


def test_system_prompts_loaded() -> None:
    # 提示词文件随包分发，读取非空
    assert pl.get_chat_system_prompt().strip()
    assert pl.get_rewrite_system_prompt().strip()


# ── DTO ──
def test_chat_request_alias_and_default() -> None:
    req = AiChatRequest.model_validate({"message": "hi", "conversationId": "abc", "providerId": 3})
    assert req.conversation_id == "abc"
    assert req.provider_id == 3
    assert req.model is None


def test_chat_request_rejects_empty_message() -> None:
    with pytest.raises(ValidationError):
        AiChatRequest.model_validate({"message": ""})


def test_rewrite_request_max_length() -> None:
    with pytest.raises(ValidationError):
        AiRewriteRequest.model_validate({"text": "x" * 5001})


# ── 会话 ID 规范化 ──
def test_normalize_conversation_id() -> None:
    assert ConversationStore.normalize_conversation_id(None) == "default"
    assert ConversationStore.normalize_conversation_id("   ") == "default"
    assert ConversationStore.normalize_conversation_id(" c1 ") == "c1"
    assert ConversationStore.new_conversation_id()