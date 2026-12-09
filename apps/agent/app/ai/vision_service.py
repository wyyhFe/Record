"""拍照 OCR 记账服务：图片 → 结构化账单意图。

与 parse_bill_intent 保持同一出参契约，前端复用现有确认卡：
{ok, amount?, direction?, categoryName?, entryDateHint?, remark?, ambiguities?}
"""

from __future__ import annotations

import json
import logging
import re
import time
from datetime import date
from typing import Any

from pydantic import BaseModel, ConfigDict, Field

from app.ai import call_log
from app.ai.gateway import AiGateway
from app.ai.prompts_loader import PROMPTS_DIR
from app.ai.provider_registry import AiProviderRegistry, ResolvedAiProvider
from app.common.response import BusinessException, ErrorCode

logger = logging.getLogger("record.ai.vision")


class ParseBillVisionRequest(BaseModel):
    """拍照识别入参（放在 service 里，避免 router 与 service 循环导入）。"""

    model_config = ConfigDict(populate_by_name=True)

    image_url: str = Field(alias="imageUrl")
    provider_id: int | None = Field(default=None, alias="providerId")
    model: str | None = None


_VISION_PROMPT_PATH = PROMPTS_DIR / "vision-bill" / "system.md"
_DEFAULT_SYSTEM_PROMPT = "你是账单识别助手，从图片中提取金额、方向、分类与日期。"


class VisionService:
    def __init__(
        self,
        registry: AiProviderRegistry,
        gateway: AiGateway,
        session_factory: Any,
    ) -> None:
        self._registry = registry
        self._gateway = gateway
        self._session_factory = session_factory

    def parse_bill(self, user_id: int, request: ParseBillVisionRequest) -> dict[str, Any]:
        image_url = (request.image_url or "").strip()
        if not image_url:
            raise BusinessException(ErrorCode.BAD_REQUEST, "缺少图片地址")
        if not image_url.startswith(("http://", "https://")):
            raise BusinessException(ErrorCode.BAD_REQUEST, "图片地址必须是 http(s) URL")

        start_time = time.monotonic()
        provider: ResolvedAiProvider | None = None
        model: str | None = None
        error_message: str | None = None
        try:
            provider = self._registry.resolve_chat_provider(user_id, request.provider_id)
            reply = self._gateway.chat_vision(
                provider,
                request.model,
                self._load_system_prompt(),
                self._build_user_prompt(),
                image_url,
            )
            result = self._parse_output(reply)
        except BusinessException as exc:
            error_message = exc.message
            raise
        except Exception as exc:  # noqa: BLE001
            error_message = str(exc) or exc.__class__.__name__
            raise BusinessException(ErrorCode.AI_ERROR, "图片识别失败，请换一张更清晰的图") from exc
        finally:
            call_log.save_bill_analysis_call_log(
                self._session_factory,
                user_id=user_id,
                provider_tag=self._gateway.provider_tag(provider) if provider else None,
                model=model,
                success=error_message is None,
                duration_ms=int((time.monotonic() - start_time) * 1000),
                error_message=call_log.short_error_message(error_message),
            )

        return result

    def _build_user_prompt(self) -> str:
        today = date.today().isoformat()
        return (
            f"请识别这张图片里的消费/收入信息（今天是 {today}）。\n"
            "输出严格按 system prompt 的 JSON 结构，不要任何额外文字。"
        )

    def _parse_output(self, reply: str) -> dict[str, Any]:
        payload = self._extract_json(reply)
        if payload is None:
            return {
                "ok": False,
                "ambiguities": ["图片内容无法识别，请手工填写或换一张更清晰的图"],
            }

        amount = payload.get("amount")
        parsed_amount: float | None = None
        if isinstance(amount, (int, float)):
            parsed_amount = float(amount)
        elif isinstance(amount, str):
            try:
                parsed_amount = float(re.sub(r"[^\d.\-]", "", amount))
            except ValueError:
                parsed_amount = None

        direction = payload.get("direction")
        if direction not in ("expense", "income"):
            direction = "expense" if parsed_amount is not None else None

        ambiguities = payload.get("ambiguities")
        return {
            "ok": parsed_amount is not None,
            "amount": parsed_amount,
            "direction": direction,
            "categoryName": self._str(payload.get("categoryName")),
            "entryDateHint": self._str(payload.get("entryDateHint")),
            "remark": self._str(payload.get("remark")),
            "ambiguities": [self._str(item) for item in ambiguities if self._str(item)]
            if isinstance(ambiguities, list)
            else [],
        }

    @staticmethod
    def _extract_json(reply: str) -> dict[str, Any] | None:
        text = reply.strip()
        try:
            parsed = json.loads(text)
            return parsed if isinstance(parsed, dict) else None
        except json.JSONDecodeError:
            pass
        match = re.search(r"\{[\s\S]*\}", text)
        if not match:
            return None
        try:
            parsed = json.loads(match.group(0))
            return parsed if isinstance(parsed, dict) else None
        except json.JSONDecodeError:
            return None

    @staticmethod
    def _str(value: object) -> str | None:
        if isinstance(value, str) and value.strip():
            return value.strip()
        return None

    @staticmethod
    def _load_system_prompt() -> str:
        try:
            return _VISION_PROMPT_PATH.read_text(encoding="utf-8").strip()
        except FileNotFoundError:
            return _DEFAULT_SYSTEM_PROMPT


_service: VisionService | None = None


def get_vision_service() -> VisionService:
    if _service is None:
        raise BusinessException(ErrorCode.SYSTEM_ERROR, "图片识别服务未初始化")
    return _service


def init_vision_service(registry: AiProviderRegistry, gateway: AiGateway, session_factory: Any) -> VisionService:
    global _service
    _service = VisionService(registry, gateway, session_factory)
    return _service
