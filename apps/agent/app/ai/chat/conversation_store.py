"""会话记忆 —— 对齐 Java AiServiceImpl 里的 Redis 会话存储（conversation + chat history）。

键规则（与 Java 完全一致，7 天 TTL）：
- record:ai:chat:{uid}:{cid}                     list，元素 "ROLE: content"（聊天记忆，裁到 chat.max_messages）
- record:ai:conversation:summary:{uid}:{cid}     string JSON 会话摘要
- record:ai:conversation:messages:{uid}:{cid}    list JSON 消息（裁到 max(max_messages,40)）
- record:ai:conversation:index:{uid}             zset 会话索引（score=updatedAt epoch ms）
"""

from __future__ import annotations

import json
import logging
import uuid
from datetime import datetime
from typing import Any

import redis

from app.core.config import settings

logger = logging.getLogger("record.ai.conversation")

CHAT_HISTORY_TTL_DAYS = 7
MAX_CONVERSATIONS = 50
DEFAULT_CONVERSATION_ID = "default"
ROLE_USER = "user"
ROLE_ASSISTANT = "assistant"
CHAT_HISTORY_TTL_SECONDS = CHAT_HISTORY_TTL_DAYS * 24 * 60 * 60


class ConversationStore:
    def __init__(self, client: redis.Redis, max_messages: int, memory_enabled: bool) -> None:
        self._r = client
        self._max_messages = max_messages
        self._memory_enabled = memory_enabled

    # ── 键构造 ──
    @staticmethod
    def _chat_key(uid: int, cid: str) -> str:
        return f"record:ai:chat:{uid}:{cid}"

    @staticmethod
    def _summary_key(uid: int, cid: str) -> str:
        return f"record:ai:conversation:summary:{uid}:{cid}"

    @staticmethod
    def _messages_key(uid: int, cid: str) -> str:
        return f"record:ai:conversation:messages:{uid}:{cid}"

    @staticmethod
    def _index_key(uid: int) -> str:
        return f"record:ai:conversation:index:{uid}"

    @staticmethod
    def normalize_conversation_id(cid: str | None) -> str:
        return cid.strip() if (cid and cid.strip()) else DEFAULT_CONVERSATION_ID

    @staticmethod
    def new_conversation_id() -> str:
        return uuid.uuid4().hex

    # ── 会话 CRUD ──
    def create_conversation(self, uid: int, title: str | None) -> dict[str, Any]:
        cid = self.new_conversation_id()
        now = self._now_iso()
        summary = {
            "id": cid,
            "title": (title or "").strip() or "新会话",
            "agentId": None,
            "knowledgeBaseId": None,
            "lastMessagePreview": "会话已创建",
            "updatedAt": now,
            "messageCount": 0,
        }
        self._r.set(self._summary_key(uid, cid), json.dumps(summary, ensure_ascii=False))
        self._r.zadd(self._index_key(uid), {cid: self._epoch_ms()})
        return summary

    def list_conversations(self, uid: int) -> list[dict[str, Any]]:
        cids = self._r.zrevrange(self._index_key(uid), 0, MAX_CONVERSATIONS - 1)
        out: list[dict[str, Any]] = []
        for raw_cid in cids:
            cid = raw_cid.decode("utf-8") if isinstance(raw_cid, bytes) else str(raw_cid)
            data = self._r.get(self._summary_key(uid, cid))
            if data:
                out.append(json.loads(data))
        return out

    def get_conversation(self, uid: int, cid: str) -> dict[str, Any] | None:
        data = self._r.get(self._summary_key(uid, cid))
        return json.loads(data) if data else None

    def delete_conversation(self, uid: int, cid: str) -> None:
        self._r.delete(self._summary_key(uid, cid))
        self._r.delete(self._messages_key(uid, cid))
        self._r.delete(self._chat_key(uid, cid))
        self._r.zrem(self._index_key(uid), cid)

    def rename_conversation(self, uid: int, cid: str, title: str) -> dict[str, Any] | None:
        """重命名会话：更新摘要标题 + 刷新 updatedAt / 索引。会话不存在返回 None。"""
        data = self._r.get(self._summary_key(uid, cid))
        if not data:
            return None
        summary: dict[str, Any] = json.loads(data)
        summary["title"] = title.strip() or summary.get("title") or "新会话"
        summary["updatedAt"] = self._now_iso()
        self._r.set(self._summary_key(uid, cid), json.dumps(summary, ensure_ascii=False))
        self._r.zadd(self._index_key(uid), {cid: self._epoch_ms()})
        return summary

    def list_messages(self, uid: int, cid: str) -> list[dict[str, Any]]:
        raws = self._r.lrange(self._messages_key(uid, cid), 0, -1)
        out: list[dict[str, Any]] = []
        for raw in raws:
            text = raw.decode("utf-8") if isinstance(raw, bytes) else raw
            if text:
                out.append(json.loads(text))
        return out

    # ── 写入一轮 ──
    def save_turn(
        self,
        uid: int,
        cid: str,
        role: str,
        content: str,
        reasoning: str | None = None,
        ai_cards: list[dict[str, Any]] | None = None,
    ) -> None:
        """写入一轮对话。ai_cards：解析型工具确认卡载荷（契约 6.1.2），随消息持久化，
        刷新后前端可回显卡片入口条；为空时不写该键（旧消息兼容）。"""
        # 1) 聊天记忆（仅 memory_enabled；思考过程与确认卡不进对话记忆，避免污染上下文）
        if self._memory_enabled:
            memory = f"{role.upper()}: {content}"
            self._r.rpush(self._chat_key(uid, cid), memory)
            self._r.expire(self._chat_key(uid, cid), CHAT_HISTORY_TTL_SECONDS)
            self._r.ltrim(self._chat_key(uid, cid), -self._max_messages, -1)
        # 2) 结构化消息（assistant 轮可带 reasoning 思考过程 / aiCards 确认卡，刷新后前端可回显）
        # aiCards 只在有确认卡时写入（旧消息兼容），因此不能从字面量推断字段类型
        msg: dict[str, Any] = {
            "id": uuid.uuid4().hex,
            "conversationId": cid,
            "role": role,
            "content": content,
            "reasoning": reasoning or "",
            "createdAt": self._now_iso(),
            "sources": [],
        }
        if ai_cards:
            msg["aiCards"] = ai_cards
        self._r.rpush(self._messages_key(uid, cid), json.dumps(msg, ensure_ascii=False))
        self._r.expire(self._messages_key(uid, cid), CHAT_HISTORY_TTL_SECONDS)
        limit = max(self._max_messages, 40)
        self._r.ltrim(self._messages_key(uid, cid), -limit, -1)
        # 3) 摘要 + 索引
        self._touch_summary(uid, cid, role, content)

    def load_chat_history(self, uid: int, cid: str, current_message: str) -> str:
        if not self._memory_enabled:
            return current_message
        # 对齐 Java：读结构化消息（user/assistant），取最后 max_messages 条拼接
        raws = self._r.lrange(self._messages_key(uid, cid), 0, -1)
        messages: list[dict[str, Any]] = []
        for raw in raws:
            text = raw.decode("utf-8") if isinstance(raw, bytes) else raw
            if not text:
                continue
            item = json.loads(text)
            if item.get("role") in {ROLE_USER, ROLE_ASSISTANT}:
                messages.append(item)
        if not messages:
            return current_message
        window = messages[-self._max_messages:]
        hist = "\n".join(f"{m['role'].upper()}: {m['content']}" for m in window)
        if not hist:
            return current_message
        return f"以下是最近的会话上下文，请参考这些内容继续回答。\n{hist}\n\n当前用户消息：\n{current_message}"

    # ── 内部 ──
    def _touch_summary(self, uid: int, cid: str, role: str, content: str) -> None:
        data = self._r.get(self._summary_key(uid, cid))
        summary = json.loads(data) if data else {
            "id": cid,
            "title": None,
            "agentId": None,
            "knowledgeBaseId": None,
            "lastMessagePreview": None,
            "updatedAt": None,
            "messageCount": 0,
        }
        count = int(summary.get("messageCount") or 0) + 1
        if not summary.get("title") and role == ROLE_USER and count <= 2:
            summary["title"] = self._abbreviate(content, 20)
        summary["lastMessagePreview"] = self._abbreviate(content, 80)
        summary["messageCount"] = count
        summary["updatedAt"] = self._now_iso()
        self._r.set(self._summary_key(uid, cid), json.dumps(summary, ensure_ascii=False))
        self._r.zadd(self._index_key(uid), {cid: self._epoch_ms()})

    @staticmethod
    def _abbreviate(text: str | None, max_len: int) -> str:
        if not text or not text.strip():
            return "新会话"
        text = text.strip()
        return text if len(text) <= max_len else text[:max_len] + "..."

    @staticmethod
    def _now_iso() -> str:
        return datetime.now().isoformat(timespec="seconds")

    @staticmethod
    def _epoch_ms() -> int:
        return int(datetime.now().timestamp() * 1000)


_client: redis.Redis | None = None
_store: ConversationStore | None = None


def init_store() -> ConversationStore:
    global _client, _store
    _client = redis.Redis(
        host=settings.redis_host,
        port=settings.redis_port,
        password=settings.redis_password or None,
        db=settings.redis_db,
        decode_responses=False,
        socket_timeout=5,
    )
    _store = ConversationStore(_client, settings.chat_max_messages, settings.chat_memory_enabled)
    return _store


def get_store() -> ConversationStore:
    if _store is None:
        raise RuntimeError("会话存储未初始化")
    return _store
