"""提示词加载 + 润写模式处理 —— 对齐 Java PromptTemplateLoader / REWRITE_MODE_*。

system.md 等提示词文件随包分发（app/ai/prompts/），UTF-8 读取。
"""

from __future__ import annotations

import logging
from pathlib import Path

logger = logging.getLogger("record.ai.prompts")

PROMPTS_DIR = Path(__file__).parent / "prompts"

SYSTEM_PROMPT_PATH = PROMPTS_DIR / "system.md"
REWRITE_SYSTEM_PROMPT_PATH = PROMPTS_DIR / "rewrite" / "system.md"

DEFAULT_SYSTEM_PROMPT = "你是生活记录助手。"
DEFAULT_REWRITE_SYSTEM_PROMPT = "你是日记润写助手。"

REWRITE_MODES = {"polish", "expand", "shorten"}

REWRITE_MODE_HINTS: dict[str, str] = {
    "polish": "在保持原意的前提下润色文字，让表达更通顺、更有文采，不要改变事实与篇幅量级。",
    "expand": "在保留原有事实与情感的基础上适度扩写，补充细节与感受，篇幅约为原文的 1.5 到 2 倍。",
    "shorten": "在保留核心内容与情感的前提下精简文字，去掉冗余表达，篇幅约为原文的一半。",
}

_REWRITE_PROMPT_TEMPLATE = (
    "请对下面这篇日记正文进行润写。\n\n"
    "【润写要求】{hint}\n\n"
    "【注意】\n"
    "1. 只输出润写后的正文，不要输出任何解释、前言或标题。\n"
    "2. 保留原文的人称、语气和事实，不要编造未提及的内容。\n"
    "3. 用中文输出。\n\n"
    "【原文】\n{text}"
)


def _load_prompt(path: Path, default: str) -> str:
    try:
        return path.read_text(encoding="utf-8").strip()
    except FileNotFoundError:
        logger.warning("提示词文件缺失：%s，使用默认提示词", path)
        return default


def get_chat_system_prompt() -> str:
    return _load_prompt(SYSTEM_PROMPT_PATH, DEFAULT_SYSTEM_PROMPT)


def get_rewrite_system_prompt() -> str:
    return _load_prompt(REWRITE_SYSTEM_PROMPT_PATH, DEFAULT_REWRITE_SYSTEM_PROMPT)


def normalize_rewrite_mode(mode: str | None) -> str:
    if mode and mode.strip().lower() in REWRITE_MODES:
        return mode.strip().lower()
    return "polish"


def build_rewrite_prompt(text: str, mode: str) -> str:
    hint = REWRITE_MODE_HINTS.get(mode, REWRITE_MODE_HINTS["polish"])
    return _REWRITE_PROMPT_TEMPLATE.format(hint=hint, text=text)
