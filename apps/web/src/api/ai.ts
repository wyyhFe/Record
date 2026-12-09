import { agentRequest } from '@/api/request';
import { AGENT_BASE_URL } from '@/config/env';
import { ossUrl } from '@/utils/oss';
import type { Pagination } from '@/types/api';
import type {
  AiCardFrame,
  AiConversationMessage,
  AiConversationSummary,
  AiToolFrame,
  BillAnalysisHistoryItem,
  BillAnalysisPayload,
  BillAnalysisResult,
  Id,
  LifeReportHistoryItem,
  LifeReportPayload,
  LifeReportResult,
  StreamAiChatOptions,
  StreamController,
} from '@/types/domain';
import { tokenStorage } from '@/utils/token-storage';

// ==================== 会话 CRUD ====================

export function fetchAiConversations() {
  return agentRequest<AiConversationSummary[]>({ url: '/ai/conversations', method: 'GET' });
}

export function createAiConversation(data?: { title?: string }) {
  return agentRequest<AiConversationSummary>({ url: '/ai/conversations', method: 'POST', data });
}

export function fetchAiConversationMessages(conversationId: string) {
  return agentRequest<AiConversationMessage[]>({
    url: `/ai/conversations/${conversationId}/messages`,
    method: 'GET',
  });
}

export function deleteAiConversation(conversationId: string) {
  return agentRequest<boolean>({ url: `/ai/conversations/${conversationId}`, method: 'DELETE' });
}

/**
 * 重命名会话。
 * TODO(backend): 后端 agent 服务需补 PUT /ai/conversations/{id}（body: { title }）。
 * 当前该接口在前端已接入，后端未实现前重命名不会持久化。
 */
export function renameAiConversation(conversationId: string, title: string) {
  return agentRequest<AiConversationSummary>({
    url: `/ai/conversations/${conversationId}`,
    method: 'PUT',
    data: { title },
  });
}

// ==================== 账单分析 ====================

/** 发起账单分析（同步接口，3~10s，调用方需 loading 态） */
export function requestBillAnalysis(payload: BillAnalysisPayload) {
  return agentRequest<BillAnalysisResult>({
    url: '/ai/bill-analysis',
    method: 'POST',
    data: payload,
  });
}

/** 账单分析历史（倒序分页） */
export function fetchBillAnalysisHistory(params?: { current?: number; size?: number }) {
  const query = `current=${params?.current ?? 1}&size=${params?.size ?? 10}`;
  return agentRequest<Pagination<BillAnalysisHistoryItem>>({
    url: `/ai/bill-analysis/history?${query}`,
    method: 'GET',
  });
}

/** 账单分析历史详情（按 id，返回完整分析结果） */
export function fetchBillAnalysisDetail(id: Id) {
  return agentRequest<BillAnalysisResult>({
    url: `/ai/bill-analysis/${id}`,
    method: 'GET',
  });
}

// ==================== 生活周报 / 月报 ====================

/** 生成生活周报/月报（同步接口，调用方需 loading 态） */
export function requestLifeReport(payload: LifeReportPayload) {
  return agentRequest<LifeReportResult>({
    url: '/ai/life-report',
    method: 'POST',
    data: payload,
  });
}

/** 报告历史（倒序分页） */
export function fetchLifeReportHistory(params?: { current?: number; size?: number }) {
  const query = `current=${params?.current ?? 1}&size=${params?.size ?? 10}`;
  return agentRequest<Pagination<LifeReportHistoryItem>>({
    url: `/ai/life-report/history?${query}`,
    method: 'GET',
  });
}

/** 报告历史详情（按 id，返回完整报告） */
export function fetchLifeReportDetail(id: Id) {
  return agentRequest<LifeReportResult>({
    url: `/ai/life-report/${id}`,
    method: 'GET',
  });
}

// ==================== SSE 流式聊天（fetch + ReadableStream） ====================

/**
 * SSE 分帧解析：以空行分隔事件块，块内 `event:` 行定事件名、`data:` 行拼接载荷。
 * 返回残余半包，供下一块 chunk 续接。（与旧小程序端 parseSseBuffer 语义一致）
 */
export function parseSseBuffer(
  buffer: string,
  onEvent: (event: string, data: string) => void,
): string {
  let remain = buffer;
  let separatorIndex = remain.indexOf('\n\n');

  while (separatorIndex !== -1) {
    const block = remain.slice(0, separatorIndex).trim();
    remain = remain.slice(separatorIndex + 2);

    if (block) {
      let eventName = 'message';
      const dataLines: string[] = [];

      block.split('\n').forEach((line) => {
        if (line.startsWith('event:')) {
          eventName = line.slice(6).trim();
          return;
        }
        if (line.startsWith('data:')) {
          // SSE 规范：data: 后只剥一个前导空格（format_sse 写入的分隔符），
          // 不能 trimStart——会吃掉载荷里的行首缩进/空格
          let dataPart = line.slice(5);
          if (dataPart.startsWith(' ')) {
            dataPart = dataPart.slice(1);
          }
          dataLines.push(dataPart);
        }
      });

      onEvent(eventName, dataLines.join('\n'));
    }

    separatorIndex = remain.indexOf('\n\n');
  }

  return remain;
}

/**
 * 流式接口兜底：后端若返回 JSON 错误信封（Content-Type: application/json）而非 SSE 流，
 * 解析出 message 交给 onError。返回 true 表示已按错误信封处理，调用方应停止后续 SSE 解析。
 * （正常 SSE 流的 Content-Type 是 text/event-stream，不会进这里）
 */
async function handleJsonErrorEnvelope(
  response: Response,
  onError?: (message: string) => void,
): Promise<boolean> {
  const contentType = response.headers.get('Content-Type') ?? '';
  if (!contentType.includes('application/json')) {
    return false;
  }
  let message = '请求失败';
  try {
    const envelope = await response.json();
    message = envelope?.message || message;
  } catch {
    // body 非 JSON（罕见），保留默认提示
  }
  onError?.(message);
  return true;
}

/**
 * 解析工具执行帧载荷（契约 §6.1.1，单行 JSON）：
 * tool_call data={name,args} / tool_result data={name,summary,ok}。
 * 解析失败返回 null（旧后端异常帧容错，不阻塞消息流）。
 */
function parseToolFrame(event: 'tool_call' | 'tool_result', dataText: string): AiToolFrame | null {
  try {
    const data = JSON.parse(dataText) as {
      name?: string;
      args?: Record<string, unknown>;
      summary?: string;
      ok?: boolean;
    };
    if (typeof data.name !== 'string' || data.name === '') {
      return null;
    }
    return {
      kind: event,
      name: data.name,
      summary:
        event === 'tool_call'
          ? JSON.stringify(data.args ?? {})
          : typeof data.summary === 'string'
            ? data.summary
            : data.ok === false
              ? '执行失败'
              : '执行完成',
      ok: event === 'tool_result' ? data.ok !== false : undefined,
    };
  } catch {
    return null;
  }
}

/** 流式聊天（H5：fetch + ReadableStream + AbortController） */
export function streamAiChat(options: StreamAiChatOptions): StreamController {
  const controller = new AbortController();
  let sseBuffer = '';
  let closed = false;

  const url = `${AGENT_BASE_URL}/ai/chat/stream`;
  const token = tokenStorage.getAccessToken();

  fetch(url, {
    method: 'POST',
    signal: controller.signal,
    headers: {
      'Content-Type': 'application/json',
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
    },
    body: JSON.stringify({
      conversationId: options.conversationId,
      message: options.message,
    }),
  })
    .then(async (response) => {
      if (!response.ok || !response.body) {
        options.onError?.(`流式请求失败（HTTP ${response.status}）`);
        return;
      }
      // 后端返回 JSON 错误信封（而非 SSE 流）时，直接弹窗并终止，避免 SSE 解析吞错
      if (await handleJsonErrorEnvelope(response, options.onError)) {
        return;
      }

      const reader = response.body.getReader();
      const decoder = new TextDecoder();

      for (;;) {
        const { done, value } = await reader.read();
        if (done || closed) {
          break;
        }
        sseBuffer += decoder.decode(value, { stream: true }).replace(/\r\n/g, '\n');
        sseBuffer = parseSseBuffer(sseBuffer, (event, dataText) => {
          if (event === 'done') {
            options.onDone?.();
            return;
          }
          if (event === 'error') {
            options.onError?.(dataText || '聊天请求失败');
            return;
          }
          if (event === 'reasoning') {
            if (dataText) options.onReasoning?.(dataText);
            return;
          }
          if (event === 'tool_call' || event === 'tool_result') {
            const frame = parseToolFrame(event, dataText);
            if (frame) options.onToolFrame?.(frame);
            return;
          }
          if (event === 'ai_card') {
            try {
              const card = JSON.parse(dataText) as AiCardFrame;
              if (card && (card.kind === 'bill' || card.kind === 'diary')) {
                options.onAiCard?.(card);
              }
            } catch {
              // 非法帧容错，不阻塞消息流
            }
            return;
          }
          if (dataText) {
            options.onMessage(dataText);
          }
        });
      }
    })
    .catch((error: unknown) => {
      if (closed) {
        return;
      }
      if (error instanceof DOMException && error.name === 'AbortError') {
        return;
      }
      options.onError?.(error instanceof Error ? error.message : '网络异常，请稍后重试');
    });

  return {
    close() {
      closed = true;
      controller.abort();
    },
  };
}

// ==================== AI 润写（日记正文，SSE 流式） ====================

export interface StreamAiRewriteOptions {
  /** 待润写原文 */
  text: string;
  /** 润写风格（默认 polish） */
  mode?: 'polish' | 'expand' | 'shorten';
  /** 收到一块润写文本（逐字追加到正文框） */
  onMessage: (chunk: string) => void;
  onDone?: () => void;
  onError?: (message: string) => void;
}

/** AI 润写（H5：fetch + ReadableStream + AbortController，SSE 流式） */
export function streamAiRewrite(options: StreamAiRewriteOptions): StreamController {
  const controller = new AbortController();
  let sseBuffer = '';
  let closed = false;

  const url = `${AGENT_BASE_URL}/ai/rewrite/stream`;
  const token = tokenStorage.getAccessToken();

  fetch(url, {
    method: 'POST',
    signal: controller.signal,
    headers: {
      'Content-Type': 'application/json',
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
    },
    body: JSON.stringify({ text: options.text, mode: options.mode ?? 'polish' }),
  })
    .then(async (response) => {
      if (!response.ok || !response.body) {
        options.onError?.(`润写请求失败（HTTP ${response.status}）`);
        return;
      }
      // 后端返回 JSON 错误信封（而非 SSE 流）时，直接弹窗并终止，避免 SSE 解析吞错
      if (await handleJsonErrorEnvelope(response, options.onError)) {
        return;
      }

      const reader = response.body.getReader();
      const decoder = new TextDecoder();

      for (;;) {
        const { done, value } = await reader.read();
        if (done || closed) {
          break;
        }
        sseBuffer += decoder.decode(value, { stream: true }).replace(/\r\n/g, '\n');
        sseBuffer = parseSseBuffer(sseBuffer, (event, dataText) => {
          if (event === 'done') {
            options.onDone?.();
            return;
          }
          if (event === 'error') {
            options.onError?.(dataText || '润写请求失败');
            return;
          }
          if (dataText) {
            options.onMessage(dataText);
          }
        });
      }
    })
    .catch((error: unknown) => {
      if (closed) {
        return;
      }
      if (error instanceof DOMException && error.name === 'AbortError') {
        return;
      }
      options.onError?.(error instanceof Error ? error.message : '网络异常，请稍后重试');
    });

  return {
    close() {
      closed = true;
      controller.abort();
    },
  };
}

// ==================== AI 推荐标签 ====================

/** AI 推荐标签载荷 */
export interface AiTagSuggestPayload {
  /** 1=日记 2=记账（对齐 TagModule） */
  moduleType: number;
  /** 用户已有标签，AI 会避开重复 */
  existingTags?: string[];
  /** 可选：最近记录内容参考，让标签更贴合 */
  context?: string;
}

/** AI 推荐标签（同步接口，返回标签名列表） */
export function fetchAiTagSuggestions(payload: AiTagSuggestPayload) {
  return agentRequest<{ tags: string[] }>({
    url: '/ai/tags/suggest',
    method: 'POST',
    data: payload,
  });
}

// ==================== 模型供应商管理（用户级） ====================

/** 供应商协议 */
export type AiProviderProtocol = 'openai-compatible' | 'anthropic';

/** 供应商视图对象（后端 camelCase，此处保持一致） */
export interface AiProviderVO {
  id: number;
  scope: 'USER' | 'SYSTEM';
  name: string;
  protocol: AiProviderProtocol;
  baseUrl: string;
  keyHint: string | null;
  hasKey: boolean;
  chatModel: string | null;
  visionModel: string | null;
  embeddingModel: string | null;
  embeddingDimensions: number | null;
  models: AiModelSpec[];
  headers: Record<string, string>;
  isDefault: boolean | null;
}

export interface AiModelSpec {
  id: string;
  name: string;
  contextWindow?: number | null;
  maxTokens?: number | null;
}

/** 拉取到的厂商可选模型（下拉项） */
export interface AiModelOption {
  id: string;
  name: string;
}

/** 新建/编辑供应商载荷（apiKey 编辑留空沿用旧 Key） */
export interface AiProviderSavePayload {
  id?: number | null;
  name: string;
  protocol: AiProviderProtocol;
  baseUrl: string;
  apiKey?: string;
  chatModel?: string;
  visionModel?: string;
  embeddingModel?: string;
  embeddingDimensions?: number;
  isDefault?: boolean;
}

/** 用户级供应商列表（含系统级兜底，前端按 scope 区分展示） */
export function fetchAiProviders() {
  return agentRequest<AiProviderVO[]>({ url: '/ai/providers', method: 'GET' });
}

/** 新建/编辑用户级供应商 */
export function saveAiProvider(data: AiProviderSavePayload) {
  return agentRequest<AiProviderVO>({ url: '/ai/providers', method: 'POST', data });
}

/** 删除用户级供应商 */
export function deleteAiProvider(providerId: number) {
  return agentRequest<boolean>({ url: `/ai/providers/${providerId}`, method: 'DELETE' });
}

/** 设为默认供应商 */
export function setDefaultAiProvider(providerId: number) {
  return agentRequest<boolean>({ url: `/ai/providers/${providerId}/default`, method: 'PUT' });
}

/** 拉取厂商可用模型（按协议调 /models，返回下拉项）。草稿用 baseUrl+apiKey，已存用 providerId */
export function fetchAiProviderModels(params: {
  providerId?: number;
  protocol?: AiProviderProtocol;
  baseUrl?: string;
  apiKey?: string;
}) {
  return agentRequest<AiModelOption[]>({
    url: '/ai/providers/models',
    method: 'POST',
    data: params,
  });
}

/** 连通性测试 */
export function testAiProvider(params: {
  providerId?: number;
  protocol?: AiProviderProtocol;
  baseUrl?: string;
  apiKey?: string;
  chatModel?: string;
  visionModel?: string;
}) {
  return agentRequest<{
    ok: boolean;
    latencyMs: number;
    model: string | null;
    reply: string | null;
    error: string | null;
  }>({ url: '/ai/providers/test', method: 'POST', data: params });
}

// ==================== 拍照 OCR 记账 ====================

export interface AiBillVisionResult {
  ok: boolean;
  amount?: number | null;
  direction?: 'expense' | 'income' | null;
  categoryName?: string | null;
  entryDateHint?: string | null;
  remark?: string | null;
  ambiguities?: string[];
}

/** 拍照识别账单：传 OSS 相对路径（内部拼完整 URL 发给 agent） */
export function parseBillImage(imagePath: string) {
  const imageUrl = /^https?:\/\//.test(imagePath) ? imagePath : ossUrl(imagePath);
  return agentRequest<AiBillVisionResult>({
    url: '/ai/vision/parse-bill',
    method: 'POST',
    data: { imageUrl },
  });
}
