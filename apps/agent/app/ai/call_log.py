"""AI 调用日志写入 biz_ai_call_log —— 对齐 Java AiServiceImpl.saveAiCallLog / saveRewriteCallLog。

所有写入包 try/except：日志失败绝不阻断主流程（只打日志）。
"""

from __future__ import annotations

import logging
from collections.abc import Callable
from datetime import datetime
from typing import Any

from sqlalchemy import text

from app.common.id_gen import next_id

logger = logging.getLogger("record.ai.calllog")

_SCENE_CHAT_STREAM = "CHAT_STREAM"
_SCENE_DIARY_REWRITE = "DIARY_REWRITE"
_SCENE_BILL_ANALYSIS = "BILL_ANALYSIS"
_SCENE_TAG_SUGGEST = "TAG_SUGGEST"
# Batch 2：LangGraph agent 工具调用（scene=AGENT_TOOL）。
# 表结构复用：provider 列存工具名（tool_name），model 列本场景为空。
_SCENE_AGENT_TOOL = "AGENT_TOOL"


def _truncate(value: str | None, max_len: int) -> str | None:
    if not value:
        return None
    return value[:max_len]


def _insert(
    session_factory: Callable[[], Any],
    *,
    account_id: int | None,
    scene: str,
    provider: str | None,
    model: str | None,
    conversation_id: str | None,
    success: bool,
    duration_ms: int | None,
    error_message: str | None,
) -> None:
    try:
        sql = text(
            "INSERT INTO biz_ai_call_log "
            "(id, account_id, scene, provider, model, conversation_id, "
            "success_flag, duration_ms, error_message, called_at) "
            "VALUES (:id, :uid, :scene, :provider, :model, :cid, :ok, :dur, :err, :at)"
        )
        params: dict[str, Any] = {
            "id": next_id(),
            "uid": account_id,
            "scene": scene,
            "provider": provider,
            "model": _truncate(model, 64),
            "cid": conversation_id,
            "ok": 1 if success else 0,
            "dur": duration_ms,
            "err": _truncate(error_message, 500),
            "at": datetime.now(),
        }
        with session_factory() as session, session.begin():
            session.execute(sql, params)
    except Exception:  # noqa: BLE001 - 调用日志失败不阻断
        logger.exception("写入 AI 调用日志失败（scene=%s）", scene)


def save_chat_call_log(
    session_factory: Callable[[], Any],
    *,
    user_id: int,
    provider_tag: str,
    model: str | None,
    conversation_id: str,
    success: bool,
    duration_ms: int | None,
    error_message: str | None,
) -> None:
    _insert(
        session_factory,
        account_id=user_id,
        scene=_SCENE_CHAT_STREAM,
        provider=provider_tag,
        model=model,
        conversation_id=conversation_id,
        success=success,
        duration_ms=duration_ms,
        error_message=error_message,
    )


def save_rewrite_call_log(
    session_factory: Callable[[], Any],
    *,
    user_id: int,
    provider_tag: str,
    model: str | None,
    success: bool,
    duration_ms: int | None,
    error_message: str | None,
) -> None:
    _insert(
        session_factory,
        account_id=user_id,
        scene=_SCENE_DIARY_REWRITE,
        provider=provider_tag,
        model=model,
        conversation_id=None,
        success=success,
        duration_ms=duration_ms,
        error_message=error_message,
    )


def save_bill_analysis_call_log(
    session_factory: Callable[[], Any],
    *,
    user_id: int,
    provider_tag: str | None,
    model: str | None,
    success: bool,
    duration_ms: int | None,
    error_message: str | None,
) -> None:
    _insert(
        session_factory,
        account_id=user_id,
        scene=_SCENE_BILL_ANALYSIS,
        provider=provider_tag,
        model=model,
        conversation_id=None,
        success=success,
        duration_ms=duration_ms,
        error_message=error_message,
    )


def save_agent_tool_call_log(
    session_factory: Callable[[], Any],
    *,
    user_id: int,
    tool_name: str,
    success: bool,
    duration_ms: int | None,
    error_message: str | None,
    conversation_id: str | None = None,
) -> None:
    """LangGraph agent 工具调用日志（Batch 2）。

    复用 biz_ai_call_log：scene=AGENT_TOOL，provider 列存工具名（VARCHAR(32) 内）。
    """
    _insert(
        session_factory,
        account_id=user_id,
        scene=_SCENE_AGENT_TOOL,
        provider=tool_name,
        model=None,
        conversation_id=conversation_id,
        success=success,
        duration_ms=duration_ms,
        error_message=error_message,
    )


def short_error_message(msg: str | None) -> str | None:
    if not msg or not msg.strip():
        return None
    return msg.strip()[:500]


def save_tag_suggest_call_log(
    session_factory: Callable[[], Any],
    *,
    user_id: int,
    provider_tag: str | None,
    model: str | None,
    success: bool,
    duration_ms: int | None,
    error_message: str | None,
) -> None:
    _insert(
        session_factory,
        account_id=user_id,
        scene=_SCENE_TAG_SUGGEST,
        provider=provider_tag,
        model=model,
        conversation_id=None,
        success=success,
        duration_ms=duration_ms,
        error_message=error_message,
    )
