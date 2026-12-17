"""Provider API Key 加解密 —— 与 Java ProviderKeyCipher 字节兼容。

关键点（必须与 Java 完全一致，否则解不开已有 biz_ai_* 行）：
- KEK 环境变量 APP_AI_PROVIDER_KEK
- AES key = SHA-256(kek.encode("utf-8")).digest() —— 永远取完整 SHA-256 摘要（32 字节）
  （Java 注释里提到可能截断，但代码里始终 digest，别被注释误导）
- AES-256-GCM：iv=12 字节随机；密文布局 = base64(iv || ciphertext || tag16)
- aad=None。Python cryptography 的 AESGCM 输出 = ciphertext||tag，与 Java GCM doFinal 一致。
"""

from __future__ import annotations

import base64
import hashlib
import os

from cryptography.hazmat.primitives.ciphers.aead import AESGCM

from app.core.common.response import BusinessException, ErrorCode

KEK_ENV = "APP_AI_PROVIDER_KEK"
_IV_LEN = 12


def _load_kek(kek: str | None) -> str:
    resolved = kek or os.environ.get(KEK_ENV, "")
    if not resolved or not resolved.strip():
        # 本地 `uv run uvicorn` 启动时，.env 由 pydantic-settings 读进 Settings
        # （app_ai_provider_kek），并不会注入 os.environ；这里兜底读 Settings，
        # 避免明明配了 .env 却报"未配置"。Docker 场景走上面的 os.environ 分支。
        from app.core.config import settings

        resolved = settings.app_ai_provider_kek or ""
    if not resolved or not resolved.strip():
        raise BusinessException(
            ErrorCode.SYSTEM_ERROR,
            "未配置 APP_AI_PROVIDER_KEK，无法解密供应商 API Key",
        )
    return resolved


def _derive_key(kek: str) -> bytes:
    return hashlib.sha256(kek.encode("utf-8")).digest()


def encrypt(plaintext: str, kek: str | None = None) -> str:
    """加密明文 -> base64(iv||ciphertext||tag)。每次随机 IV。"""
    key = _derive_key(_load_kek(kek))
    iv = os.urandom(_IV_LEN)
    ct = AESGCM(key).encrypt(iv, plaintext.encode("utf-8"), None)
    return base64.b64encode(iv + ct).decode("utf-8")


def decrypt(cipher_text_base64: str, kek: str | None = None) -> str:
    """解密 base64(iv||ciphertext||tag) -> 明文。"""
    key = _derive_key(_load_kek(kek))
    combined = base64.b64decode(cipher_text_base64)
    iv, ct = combined[:_IV_LEN], combined[_IV_LEN:]
    return AESGCM(key).decrypt(iv, ct, None).decode("utf-8")


def hint(plaintext: str | None) -> str | None:
    """取末 4 位作为脱敏提示；长度不足 8 返回 None（对齐 Java hint）。"""
    if not plaintext or len(plaintext) < 8:
        return None
    return plaintext[-4:]
