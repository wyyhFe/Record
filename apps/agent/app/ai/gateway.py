"""模型网关 —— 对齐 Java AiGateway，直连 OpenAI 兼容接口（httpx）。

- chat_text：非流式，返回完整文本
- chat_stream：流式，逐 token 产出；零增量但 final message 有内容时回退发全文
- baseUrl 必须是含 /v1 的完整前缀（如 https://api.deepseek.com/v1），与 Java OpenAiCompatibleProtocol 约定一致；
  本模块在 base_url 末尾补 "/" 后拼接 chat/completions。
"""

from __future__ import annotations

import json
import logging
from collections.abc import Iterator

import httpx

from app.ai.provider_registry import ResolvedAiProvider
from app.common.response import BusinessException, ErrorCode
from app.config import settings

logger = logging.getLogger("record.ai.gateway")

# Anthropic Messages API 版本（拉模型 + chat 都带）
ANTHROPIC_VERSION = "2023-06-01"
PROTOCOL_ANTHROPIC = "anthropic"


class AiGateway:
    def __init__(self) -> None:
        self._timeout = settings.chat_timeout_seconds

    @staticmethod
    def _is_anthropic(provider: ResolvedAiProvider) -> bool:
        return (provider.protocol or "").lower() == PROTOCOL_ANTHROPIC

    def provider_tag(self, provider: ResolvedAiProvider) -> str:
        return (provider.protocol or "").lower() or "unknown"

    def require_chat_model(self, provider: ResolvedAiProvider, requested_model: str | None) -> str:
        model = provider.effective_chat_model(requested_model)
        if not model:
            raise BusinessException(
                ErrorCode.AI_ERROR,
                f"供应商「{provider.name}」未配置默认聊天模型，请在请求中指定 model 或编辑供应商设置",
            )
        return model

    def chat_text(
        self,
        provider: ResolvedAiProvider,
        requested_model: str | None,
        system_prompt: str,
        user_prompt: str,
    ) -> str:
        model = self.require_chat_model(provider, requested_model)
        payload = self._build_payload(provider, model, system_prompt, user_prompt, stream=False)
        with self._client(provider) as client:
            data = self._post_chat(client, provider, payload)
        content = self._extract_message_content(provider, data)
        if not content:
            raise BusinessException(ErrorCode.AI_ERROR, "AI 返回内容为空")
        return content

    def chat_vision(
        self,
        provider: ResolvedAiProvider,
        requested_model: str | None,
        system_prompt: str,
        user_prompt: str,
        image_url: str,
    ) -> str:
        """看图问答：把图片 URL 和文字一起发给视觉模型（非流式）。

        模型取 requested_model > provider.vision_model；两者都没有时抛可读错误，
        不去回退 chat_model（文本模型多半不支持图片，回退只会得到莫名其妙的报错）。
        """
        model = (requested_model or "").strip() or (provider.vision_model or "").strip()
        if not model:
            raise BusinessException(
                ErrorCode.AI_ERROR,
                f"供应商「{provider.name}」未配置视觉模型，请在模型设置里填写 visionModel",
            )
        payload = self._build_vision_payload(provider, model, system_prompt, user_prompt, image_url)
        with self._client(provider) as client:
            data = self._post_chat(client, provider, payload)
        content = self._extract_message_content(provider, data)
        if not content:
            raise BusinessException(ErrorCode.AI_ERROR, "AI 返回内容为空")
        return content

    def chat_stream(
        self,
        provider: ResolvedAiProvider,
        requested_model: str | None,
        system_prompt: str,
        user_prompt: str,
    ) -> Iterator[tuple[str, str]]:
        """流式产出 token；返回后由调用方判断是否为空回复。

        增量用 ``("reasoning", text)`` / ``("content", text)`` 二元组区分思考与正文：
        思考型模型（如 sensenova-6.8-flash）会先吐 reasoning token，调用方可据此
        提前渲染"思考中"过程，避免长时间空白等待。
        """
        model = self.require_chat_model(provider, requested_model)
        payload = self._build_payload(provider, model, system_prompt, user_prompt, stream=True)
        collected: list[str] = []
        url = self._chat_url(provider)
        with self._client(provider) as client, client.stream("POST", url, json=payload) as response:
            self._raise_for_error(response, provider)
            for kind, text in self._iter_sse_tokens(response, provider):
                if kind == "content":
                    collected.append(text)
                yield (kind, text)
        # 兜底：零增量但 final message 有内容（少数兼容端不吐增量）
        if not collected:
            logger.info("流式零增量，回退到最终 message（provider=%s model=%s）", provider.describe(), model)

    # ── Embeddings（第 3 步 RAG 用，直连 OpenAI 兼容 /embeddings）──

    def embed_all(self, provider: ResolvedAiProvider, texts: list[str]) -> list[list[float]]:
        """批量向量。空输入返回 []。模型取 embedding_model，缺失则报 AI_ERROR。"""
        if not texts:
            return []
        model = provider.embedding_model
        if not model:
            raise BusinessException(
                ErrorCode.AI_ERROR,
                f"供应商「{provider.name}」未配置向量（embedding）模型，无法用于知识库",
            )
        payload: dict[str, object] = {"model": model, "input": texts}
        with self._client(provider) as client:
            data = self._embeddings_post(client, provider, payload)
        rows = data.get("data")
        if not isinstance(rows, list):
            raise BusinessException(ErrorCode.AI_ERROR, "AI 向量响应格式异常")
        vectors: list[list[float]] = []
        for row in rows:
            vec = row.get("embedding") if isinstance(row, dict) else None
            if not isinstance(vec, list):
                raise BusinessException(ErrorCode.AI_ERROR, "AI 向量响应格式异常")
            vectors.append([float(x) for x in vec])
        if len(vectors) != len(texts):
            raise BusinessException(ErrorCode.AI_ERROR, "AI 向量返回数量与输入不一致")
        return vectors

    def embedding_dimension(self, provider: ResolvedAiProvider, sample_text: str = "维度探测") -> int:
        """用一次真实向量探测维度（与供应商声明的 embedding_dimensions 相互校验用）。"""
        vectors = self.embed_all(provider, [sample_text])
        return len(vectors[0]) if vectors else 0

    def test_chat(
        self,
        provider: ResolvedAiProvider,
        model: str,
        system_prompt: str,
        user_prompt: str,
    ) -> str:
        """连通性测试：用测试专用的短超时 + 小 max_tokens 走一次非流式补全（对齐 Java buildChatModel + chat）。"""
        payload = self._build_payload(provider, model, system_prompt, user_prompt, stream=False)
        payload["max_tokens"] = 64  # TEST_MAX_TOKENS，连通性测试只需短回复
        with httpx.Client(
            base_url=self._base_url(provider),
            headers=self._test_headers(provider),
            timeout=15.0,  # TEST_TIMEOUT_SECONDS
        ) as client:
            data = self._post_chat(client, provider, payload)
        content = self._extract_message_content(provider, data)
        return content or ""

    def _test_headers(self, provider: ResolvedAiProvider) -> dict[str, str]:
        headers = {"Content-Type": "application/json"}
        if self._is_anthropic(provider):
            if provider.api_key:
                headers["x-api-key"] = provider.api_key
            headers["anthropic-version"] = ANTHROPIC_VERSION
        elif provider.api_key:
            headers["Authorization"] = f"Bearer {provider.api_key}"
        headers.update(provider.headers)
        return headers

    def _embeddings_post(
        self, client: httpx.Client, provider: ResolvedAiProvider, payload: dict[str, object]
    ) -> dict[str, object]:
        with client.stream("POST", "embeddings", json=payload) as response:
            self._raise_for_error(response, provider)
            body = b"".join(response.iter_bytes())
        try:
            parsed: object = json.loads(body.decode("utf-8"))
        except (json.JSONDecodeError, UnicodeDecodeError) as exc:
            raise BusinessException(ErrorCode.AI_ERROR, f"AI 向量响应解析失败：{exc}") from exc
        if not isinstance(parsed, dict):
            raise BusinessException(ErrorCode.AI_ERROR, "AI 向量响应格式异常")
        return parsed

    # ── HTTP 组装 ──
    def _client(self, provider: ResolvedAiProvider) -> httpx.Client:
        # Accept-Encoding: identity —— 关键。httpx 默认带 gzip/br，上游会把 SSE 流压缩，
        # gzip 解压需攒满一个块才输出，导致 token 被缓冲到末尾一次性刷出（看着不像流式）。
        # 强制 identity 让上游不压缩，逐 token 实时到达。
        headers = {"Content-Type": "application/json", "Accept-Encoding": "identity"}
        if self._is_anthropic(provider):
            if provider.api_key:
                headers["x-api-key"] = provider.api_key
            headers["anthropic-version"] = ANTHROPIC_VERSION
        elif provider.api_key:
            headers["Authorization"] = f"Bearer {provider.api_key}"
        headers.update(provider.headers)
        return httpx.Client(base_url=self._base_url(provider), headers=headers, timeout=self._timeout)

    @staticmethod
    def _base_url(provider: ResolvedAiProvider) -> str:
        base = provider.base_url.rstrip("/")
        return base + "/"

    def _chat_url(self, provider: ResolvedAiProvider) -> str:
        # Anthropic Messages API 与 OpenAI 兼容接口的路径不同
        return "v1/messages" if self._is_anthropic(provider) else "chat/completions"

    def _build_payload(
        self,
        provider: ResolvedAiProvider,
        model: str,
        system_prompt: str,
        user_prompt: str,
        stream: bool,
    ) -> dict[str, object]:
        if self._is_anthropic(provider):
            # Anthropic Messages：system 独立字段，messages 只放 user/assistant
            return {
                "model": model,
                "stream": stream,
                "temperature": settings.chat_temperature,
                "max_tokens": settings.chat_max_tokens,
                "system": system_prompt,
                "messages": [{"role": "user", "content": user_prompt}],
            }
        return {
            "model": model,
            "stream": stream,
            "temperature": settings.chat_temperature,
            "max_tokens": settings.chat_max_tokens,
            "messages": [
                {"role": "system", "content": system_prompt},
                {"role": "user", "content": user_prompt},
            ],
        }

    def _build_vision_payload(
        self,
        provider: ResolvedAiProvider,
        model: str,
        system_prompt: str,
        user_prompt: str,
        image_url: str,
    ) -> dict[str, object]:
        """看图请求体：两种协议的图片块格式不同，这里分别组装。

        - OpenAI 兼容：content 数组里放 {"type":"image_url","image_url":{"url":...}}
        - Anthropic：content 数组里放 {"type":"image","source":{"type":"url","url":...}}
        """
        if self._is_anthropic(provider):
            return {
                "model": model,
                "stream": False,
                "temperature": settings.chat_temperature,
                "max_tokens": settings.chat_max_tokens,
                "system": system_prompt,
                "messages": [
                    {
                        "role": "user",
                        "content": [
                            {"type": "image", "source": {"type": "url", "url": image_url}},
                            {"type": "text", "text": user_prompt},
                        ],
                    }
                ],
            }
        return {
            "model": model,
            "stream": False,
            "temperature": settings.chat_temperature,
            "max_tokens": settings.chat_max_tokens,
            "messages": [
                {"role": "system", "content": system_prompt},
                {
                    "role": "user",
                    "content": [
                        {"type": "text", "text": user_prompt},
                        {"type": "image_url", "image_url": {"url": image_url}},
                    ],
                },
            ],
        }

    def _post_chat(
        self, client: httpx.Client, provider: ResolvedAiProvider, payload: dict[str, object]
    ) -> dict[str, object]:
        """非流式 chat 补全：按协议落到对应路径，解析 JSON。"""
        with client.stream("POST", self._chat_url(provider), json=payload) as response:
            self._raise_for_error(response, provider)
            body = b"".join(response.iter_bytes())
        try:
            parsed: object = json.loads(body.decode("utf-8"))
        except (json.JSONDecodeError, UnicodeDecodeError) as exc:
            raise BusinessException(ErrorCode.AI_ERROR, f"AI 响应解析失败：{exc}") from exc
        if not isinstance(parsed, dict):
            raise BusinessException(ErrorCode.AI_ERROR, "AI 响应格式异常")
        return parsed

    def _raise_for_error(self, response: httpx.Response, provider: ResolvedAiProvider) -> None:
        if response.status_code < 400:
            return
        try:
            body = response.read().decode("utf-8")
        except Exception:  # noqa: BLE001
            body = ""
        logger.error("上游 %s 返回 %s：%s", provider.describe(), response.status_code, body[:500])
        raise BusinessException(ErrorCode.AI_ERROR, f"上游模型接口返回 {response.status_code}，请稍后重试")

    @staticmethod
    def _iter_lines_unbuffered(response: httpx.Response) -> Iterator[str]:
        """逐字节读取 SSE 行，绕过 httpx iter_lines() 的内部缓冲。

        iter_lines() 会等攒够一个内部 chunk 才吐行，导致上游 token 被攒到末尾一次性刷出；
        这里用 iter_bytes() 拿到字节即解码、遇换行立刻 yield，保证 token 实时流式产出。
        """
        buffer = ""
        for raw in response.iter_bytes():
            if not raw:
                continue
            buffer += raw.decode("utf-8", errors="replace")
            while "\n" in buffer:
                line, buffer = buffer.split("\n", 1)
                yield line.rstrip("\r")
        if buffer:
            yield buffer.rstrip("\r")

    def _iter_sse_tokens(self, response: httpx.Response, provider: ResolvedAiProvider) -> Iterator[tuple[str, str]]:
        """解析 SSE data: 行，按协议取增量文本；返回 (kind, text)，kind 为 "content" 或 "reasoning"。"""
        anthropic = self._is_anthropic(provider)
        for line in self._iter_lines_unbuffered(response):
            if not line:
                continue
            line = line.strip()
            if not line.startswith("data:"):
                continue
            data = line[5:].strip()
            if not data:
                continue
            if data == "[DONE]":
                return
            try:
                chunk = json.loads(data)
            except json.JSONDecodeError:
                continue
            # Anthropic 流式：message_stop 事件标志结束
            if anthropic and chunk.get("type") == "message_stop":
                return
            token = self._extract_delta(chunk, anthropic)
            if token:
                yield token

    @staticmethod
    def _extract_delta(chunk: dict[str, object], anthropic: bool) -> tuple[str, str] | None:
        """取增量文本，返回 (kind, text)：kind="content" 正文 / "reasoning" 思考增量。"""
        if anthropic:
            # Anthropic 流式增量：{type:"content_block_delta", delta:{type:"text_delta", text:"..."}}
            if chunk.get("type") != "content_block_delta":
                return None
            delta = chunk.get("delta")
            if isinstance(delta, dict):
                text = delta.get("text")
                if isinstance(text, str) and text:
                    return ("content", text)
            return None
        choices = chunk.get("choices")
        if not choices or not isinstance(choices, list):
            return None
        first = choices[0]
        if not isinstance(first, dict):
            return None
        delta = first.get("delta")
        if isinstance(delta, dict):
            # 思考型模型（sensenova/deepseek-r1 等）：reasoning 增量与正文分开字段
            reasoning = delta.get("reasoning") or delta.get("reasoning_content")
            if isinstance(reasoning, str) and reasoning:
                return ("reasoning", reasoning)
            content = delta.get("content")
            if isinstance(content, str) and content:
                return ("content", content)
        message = first.get("message")
        if isinstance(message, dict):
            content = message.get("content")
            if isinstance(content, str) and content:
                return ("content", content)
        return None

    def _extract_message_content(self, provider: ResolvedAiProvider, data: dict[str, object]) -> str | None:
        if self._is_anthropic(provider):
            # Anthropic Messages 响应：{content:[{type:"text", text:"..."}], ...}
            content = data.get("content")
            if isinstance(content, list):
                parts = [
                    block.get("text")
                    for block in content
                    if isinstance(block, dict) and isinstance(block.get("text"), str)
                ]
                joined = "".join(part for part in parts if isinstance(part, str))
                return joined or None
            return None
        choices = data.get("choices")
        if not choices or not isinstance(choices, list):
            return None
        first = choices[0]
        if not isinstance(first, dict):
            return None
        message = first.get("message")
        if isinstance(message, dict):
            content = message.get("content")
            if isinstance(content, str) and content:
                return content
        return None

    # ── 拉取厂商可用模型列表（协议各自适配）──
    def list_models(self, provider: ResolvedAiProvider) -> list[dict[str, str]]:
        """调厂商 /models 接口，返回 [{id, name}]。抛 BusinessException。

        先按供应商声明的协议拉；若 Anthropic 端点 404（如 DeepSeek 的 /anthropic
        代理只暴露 /v1/messages，模型列表挂在 OpenAI 兼容 base 上），则回退到推导
        出的 OpenAI 兼容 base 再拉一次。
        """
        is_anthropic = self._is_anthropic(provider)
        path = "v1/models" if is_anthropic else "models"
        headers = {"Content-Type": "application/json"}
        if provider.api_key:
            if is_anthropic:
                headers["x-api-key"] = provider.api_key
            else:
                headers["Authorization"] = f"Bearer {provider.api_key}"
        if is_anthropic:
            headers["anthropic-version"] = ANTHROPIC_VERSION
        headers.update(provider.headers)

        primary_url = self._base_url(provider) + path
        try:
            with httpx.Client(timeout=15.0) as client:
                response = client.get(primary_url, headers=headers)
        except httpx.HTTPError as exc:
            raise BusinessException(ErrorCode.AI_ERROR, f"拉取模型列表失败：{exc}") from exc

        # Anthropic 端点 404 → 回退到 OpenAI 兼容 base 的 /models
        if is_anthropic and response.status_code == 404:
            fallback = self._derive_openai_models_url(provider)
            if fallback:
                logger.info("Anthropic 模型列表 404，回退 OpenAI 兼容端点：%s", fallback)
                fb_headers = {"Content-Type": "application/json"}
                if provider.api_key:
                    fb_headers["Authorization"] = f"Bearer {provider.api_key}"
                fb_headers.update(provider.headers)
                try:
                    with httpx.Client(timeout=15.0) as client:
                        response = client.get(fallback, headers=fb_headers)
                except httpx.HTTPError as exc:
                    raise BusinessException(ErrorCode.AI_ERROR, f"拉取模型列表失败：{exc}") from exc

        if response.status_code >= 400:
            logger.error("拉取模型列表 %s 返回 %s：%s", provider.describe(), response.status_code, response.text[:300])
            # 仍 404 = 厂商确实没暴露模型列表接口，返回专用码供前端降级为手动填模型名
            if response.status_code == 404:
                raise BusinessException(
                    ErrorCode.AI_PROVIDER_MODELS_UNSUPPORTED,
                    "该厂商未提供模型列表接口，请手动填写模型名",
                )
            raise BusinessException(ErrorCode.AI_ERROR, f"厂商返回 {response.status_code}，拉取模型列表失败")
        return self._parse_models_response(response)

    @staticmethod
    def _derive_openai_models_url(provider: ResolvedAiProvider) -> str | None:
        """由 Anthropic base 推导 OpenAI 兼容的 /models URL。

        常见约定：Anthropic 代理 = OpenAI base + "/anthropic"
        （如 https://api.deepseek.com/anthropic → https://api.deepseek.com/models）。
        """
        base = provider.base_url.rstrip("/")
        if base.lower().endswith("/anthropic"):
            openai_base = base[: -len("/anthropic")].rstrip("/")
            return f"{openai_base}/models"
        return None

    def _parse_models_response(self, response: httpx.Response) -> list[dict[str, str]]:
        """解析厂商 /models 响应（兼容 OpenAI {data:[{id,name}]} 与 Anthropic display_name）。"""
        try:
            data: object = response.json()
        except (json.JSONDecodeError, UnicodeDecodeError) as exc:
            raise BusinessException(ErrorCode.AI_ERROR, f"模型列表响应解析失败：{exc}") from exc
        if not isinstance(data, dict) or not isinstance(data.get("data"), list):
            raise BusinessException(ErrorCode.AI_ERROR, "模型列表响应格式异常")
        options: list[dict[str, str]] = []
        seen: set[str] = set()
        for item in data["data"]:
            if not isinstance(item, dict):
                continue
            model_id = str(item.get("id", "")).strip()
            if not model_id or model_id in seen:
                continue
            seen.add(model_id)
            name = str(item.get("display_name") or item.get("name") or model_id).strip()
            options.append({"id": model_id, "name": name})
        return options


_gateway: AiGateway | None = None


def get_gateway() -> AiGateway:
    if _gateway is None:
        raise BusinessException(ErrorCode.SYSTEM_ERROR, "模型网关未初始化")
    return _gateway


def init_gateway() -> AiGateway:
    global _gateway
    _gateway = AiGateway()
    return _gateway
