import { http } from "@/utils/http";
import { getToken } from "@/utils/auth";
import type { ApiResult } from "./diary";

/** AI 域（Python agent）走 /agent 前缀，与 knowledge.ts 保持一致 */
const AGENT_BASE = { baseURL: "/agent" };

export type AiConversationSummary = {
  id: string;
  title?: string;
  createdAt?: string;
  updatedAt?: string;
};

export type AiConversationMessage = {
  id?: string;
  role: "user" | "assistant" | string;
  content: string;
  createdAt?: string;
};

export const fetchAiConversations = () => {
  return http.request<ApiResult<AiConversationSummary[]>>(
    "get",
    "/ai/conversations",
    AGENT_BASE as any
  );
};

export const createAiConversation = (data?: { title?: string }) => {
  return http.request<ApiResult<AiConversationSummary>>(
    "post",
    "/ai/conversations",
    { data, ...AGENT_BASE } as any
  );
};

export const fetchAiConversationMessages = (conversationId: string) => {
  return http.request<ApiResult<AiConversationMessage[]>>(
    "get",
    `/ai/conversations/${conversationId}/messages`,
    AGENT_BASE as any
  );
};

/**
 * 解析 SSE 缓冲：返回未消费的尾部，逐帧回调。
 *
 * 帧格式沿用 agent 契约（message / reasoning / tool_call / tool_result / error / done），
 * 与 H5 端同一套，改协议要先改 todos/agent/agent-integration-plan.md。
 */
function parseSseBuffer(
  buffer: string,
  onFrame: (event: string, data: string) => void
): string {
  const blocks = buffer.split("\n\n");
  const rest = blocks.pop() ?? "";
  for (const block of blocks) {
    let event = "message";
    const dataLines: string[] = [];
    for (const line of block.split("\n")) {
      if (line.startsWith("event:")) event = line.slice(6).trim();
      else if (line.startsWith("data:")) dataLines.push(line.slice(5).trim());
    }
    if (dataLines.length) onFrame(event, dataLines.join("\n"));
  }
  return rest;
}

export type StreamAiChatOptions = {
  conversationId: string;
  message: string;
  onChunk?: (text: string) => void;
  onReasoning?: (text: string) => void;
  onDone?: () => void;
  onError?: (message: string) => void;
};

/** 流式对话：SSE 帧 → 增量回调；返回可中止的控制器 */
export function streamAiChat(options: StreamAiChatOptions) {
  const controller = new AbortController();
  const token = getToken();
  let buffer = "";
  let closed = false;

  fetch("/agent/ai/chat/stream", {
    method: "POST",
    signal: controller.signal,
    headers: {
      "Content-Type": "application/json",
      ...(token?.accessToken
        ? { Authorization: `Bearer ${token.accessToken}` }
        : {})
    },
    body: JSON.stringify({
      conversationId: options.conversationId,
      message: options.message
    })
  })
    .then(async response => {
      if (!response.ok || !response.body) {
        options.onError?.(`流式请求失败（HTTP ${response.status}）`);
        return;
      }
      const reader = response.body.getReader();
      const decoder = new TextDecoder();
      for (;;) {
        const { done, value } = await reader.read();
        if (done || closed) break;
        buffer += decoder
          .decode(value, { stream: true })
          .replace(/\r\n/g, "\n");
        buffer = parseSseBuffer(buffer, (event, data) => {
          if (event === "done") {
            options.onDone?.();
            return;
          }
          if (event === "error") {
            options.onError?.(data || "对话失败");
            return;
          }
          if (event === "reasoning") {
            if (data) options.onReasoning?.(data);
            return;
          }
          // tool_call / tool_result 暂不展示，等做工具轨迹再消费
          if (event === "message") options.onChunk?.(data);
        });
      }
      options.onDone?.();
    })
    .catch(error => {
      if (closed) return;
      options.onError?.(error?.message ?? "网络异常");
    });

  return {
    abort: () => {
      closed = true;
      controller.abort();
    }
  };
}
