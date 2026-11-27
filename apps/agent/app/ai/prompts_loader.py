"""提示词加载 + 润写模式处理 —— 对齐 Java PromptTemplateLoader / REWRITE_MODE_*。

system.md 等提示词文件随包分发（app/ai/prompts/），UTF-8 读取。
"""

from __future__ import annotations

import logging
from pathlib import Path

logger = logging.getLogger("record.ai.prompts")

PROMPTS_DIR = Path(__file__).parent / "prompts"

SYSTEM_PROMPT_PATH = PROMPTS_DIR / "system.md"
STYLE_SPEC_PATH = PROMPTS_DIR / "style-spec.md"
REWRITE_SYSTEM_PROMPT_PATH = PROMPTS_DIR / "rewrite" / "system.md"

DEFAULT_SYSTEM_PROMPT = "你是生活记录助手。"
DEFAULT_REWRITE_SYSTEM_PROMPT = "你是日记润写助手。"
DEFAULT_TAG_SUGGEST_SYSTEM_PROMPT = (
    "你是标签推荐助手。根据用户记录的模块，推荐一批简洁、实用、可复用的标签。"
    "只输出一个 JSON 字符串数组，不要任何解释、前缀或 Markdown 代码块。"
)

TAG_SUGGEST_MODULE_HINTS: dict[int, str] = {
    1: "日记 / 生活记录：推荐覆盖日常场景的标签（如出行、饮食、情绪、运动、读书、工作、家庭、朋友聚会等），"
    "偏生活化、可长期复用，单个标签 2 到 4 个汉字。",
    2: "记账 / 账单：推荐覆盖常见收支分类场景的标签（如餐饮、交通、购物、居住、娱乐、医疗、工资、红包、旅行等），"
    "偏消费/收入场景，单个标签 2 到 4 个汉字。",
}

_TAG_SUGGEST_PROMPT_TEMPLATE = (
    "请为{module_hint}\n\n"
    "【要求】\n"
    "1. 推荐正好 {count} 个标签，去重，单个标签 2 到 4 个汉字。\n"
    "2. 标签要通用、可复用，不要过于小众或一次性。\n"
    "{existing_line}"
    "3. 只输出一个 JSON 字符串数组，例如 [\"美食\", \"旅行\", \"运动\"]，不要任何解释或代码块标记。\n"
    "{context_line}"
)


def get_tag_suggest_system_prompt() -> str:
    return _load_prompt(
        PROMPTS_DIR / "tag-suggest" / "system.md",
        DEFAULT_TAG_SUGGEST_SYSTEM_PROMPT,
    )


def build_tag_suggest_prompt(
    module_type: int,
    count: int,
    existing_tags: list[str],
    context: str | None,
) -> str:
    module_hint = TAG_SUGGEST_MODULE_HINTS.get(module_type, TAG_SUGGEST_MODULE_HINTS[1])
    existing_line = ""
    if existing_tags:
        existing_line = "2. 用户已有以下标签，不要重复推荐：" + "、".join(existing_tags) + "。\n"
    context_line = ""
    if context and context.strip():
        context_line = "\n可参考用户最近的记录内容来让标签更贴合：\n" + context.strip() + "\n"
    return _TAG_SUGGEST_PROMPT_TEMPLATE.format(
        module_hint=module_hint,
        count=count,
        existing_line=existing_line,
        context_line=context_line,
    )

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
    """chat 系统提示词 = 业务规则（system.md）+ 内容排版规范（style-spec.md）。

    排版规范原文见 app/ai/prompts/style-spec.md，作为附录拼在业务规则后，
    让每次对话生成都遵循统一的 Markdown 排版/语气/事实约束。
    """
    base = _load_prompt(SYSTEM_PROMPT_PATH, DEFAULT_SYSTEM_PROMPT)
    style = _load_prompt(STYLE_SPEC_PATH, "")
    if not style:
        return base
    return f"{base}\n\n---\n\n# 附：内容生成与 Markdown 排版规范\n\n{style}"


def get_rewrite_system_prompt() -> str:
    return _load_prompt(REWRITE_SYSTEM_PROMPT_PATH, DEFAULT_REWRITE_SYSTEM_PROMPT)


def normalize_rewrite_mode(mode: str | None) -> str:
    if mode and mode.strip().lower() in REWRITE_MODES:
        return mode.strip().lower()
    return "polish"


def build_rewrite_prompt(text: str, mode: str) -> str:
    hint = REWRITE_MODE_HINTS.get(mode, REWRITE_MODE_HINTS["polish"])
    return _REWRITE_PROMPT_TEMPLATE.format(hint=hint, text=text)
