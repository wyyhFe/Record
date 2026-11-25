import { agentRequest } from '@/api/request'
import { AGENT_BASE_URL } from '@/config/env'
import type { Pagination } from '@/types/api'
import type {
  AiConversationMessage,
  AiConversationSummary,
  BillAnalysisHistoryItem,
  BillAnalysisPayload,
  BillAnalysisResult,
  StreamAiChatOptions,
  StreamController
} from '@/types/domain'
import { tokenStorage } from '@/utils/token-storage'

// ==================== 会话 CRUD ====================

export function fetchAiConversations() {
  return agentRequest<AiConversationSummary[]>({ url: '/ai/conversations', method: 'GET' })
}

export function createAiConversation(data?: { title?: string }) {
  return agentRequest<AiConversationSummary>({ url: '/ai/conversations', method: 'POST', data })
}

export function fetchAiConversationMessages(conversationId: string) {
  return agentRequest<AiConversationMessage[]>({
    url: `/ai/conversations/${conversationId}/messages`,
    method: 'GET'
  })
}

export function deleteAiConversation(conversationId: string) {
  return agentRequest<boolean>({ url: `/ai/conversations/${conversationId}`, method: 'DELETE' })
}

// ==================== 账单分析 ====================

/** 发起账单分析（同步接口，3~10s，调用方需 loading 态） */
export function requestBillAnalysis(payload: BillAnalysisPayload) {
  return agentRequest<BillAnalysisResult>({ url: '/ai/bill-analysis', method: 'POST', data: payload })
}

/** 账单分析历史（倒序分页） */
export function fetchBillAnalysisHistory(params?: { current?: number; size?: number }) {
  const query = `current=${params?.current ?? 1}&size=${params?.size ?? 10}`
  return agentRequest<Pagination<BillAnalysisHistoryItem>>({
    url: `/ai/bill-analysis/history?${query}`,
    method: 'GET'
  })
}

// ==================== SSE 流式聊天（fetch + ReadableStream） ====================

/**
 * SSE 分帧解析：以空行分隔事件块，块内 `event:` 行定事件名、`data:` 行拼接载荷。
 * 返回残余半包，供下一块 chunk 续接。（与旧小程序端 parseSseBuffer 语义一致）
 */
export function parseSseBuffer(
  buffer: string,
  onEvent: (event: string, data: string) => void
): string {
  let remain = buffer
  let separatorIndex = remain.indexOf('\n\n')

  while (separatorIndex !== -1) {
    const block = remain.slice(0, separatorIndex).trim()
    remain = remain.slice(separatorIndex + 2)

    if (block) {
      let eventName = 'message'
      const dataLines: string[] = []

      block.split('\n').forEach((line) => {
        if (line.startsWith('event:')) {
          eventName = line.slice(6).trim()
          return
        }
        if (line.startsWith('data:')) {
          dataLines.push(line.slice(5).trimStart())
        }
      })

      onEvent(eventName, dataLines.join('\n'))
    }

    separatorIndex = remain.indexOf('\n\n')
  }

  return remain
}

/** 流式聊天（H5：fetch + ReadableStream + AbortController） */
export function streamAiChat(options: StreamAiChatOptions): StreamController {
  const controller = new AbortController()
  let sseBuffer = ''
  let closed = false

  const url = `${AGENT_BASE_URL}/ai/chat/stream`
  const token = tokenStorage.getAccessToken()

  fetch(url, {
    method: 'POST',
    signal: controller.signal,
    headers: {
      'Content-Type': 'application/json',
      ...(token ? { Authorization: `Bearer ${token}` } : {})
    },
    body: JSON.stringify({
      conversationId: options.conversationId,
      message: options.message
    })
  })
    .then(async (response) => {
      if (!response.ok || !response.body) {
        options.onError?.(`流式请求失败（HTTP ${response.status}）`)
        return
      }

      const reader = response.body.getReader()
      const decoder = new TextDecoder()

      for (;;) {
        const { done, value } = await reader.read()
        if (done || closed) {
          break
        }
        sseBuffer += decoder.decode(value, { stream: true }).replace(/\r\n/g, '\n')
        sseBuffer = parseSseBuffer(sseBuffer, (event, dataText) => {
          if (event === 'done') {
            options.onDone?.()
            return
          }
          if (event === 'error') {
            options.onError?.(dataText || '聊天请求失败')
            return
          }
          if (dataText) {
            options.onMessage(dataText)
          }
        })
      }
    })
    .catch((error: unknown) => {
      if (closed) {
        return
      }
      if (error instanceof DOMException && error.name === 'AbortError') {
        return
      }
      options.onError?.(error instanceof Error ? error.message : '网络异常，请稍后重试')
    })

  return {
    close() {
      closed = true
      controller.abort()
    }
  }
}

// ==================== AI 润写（日记正文，SSE 流式） ====================

export interface StreamAiRewriteOptions {
  /** 待润写原文 */
  text: string
  /** 润写风格（默认 polish） */
  mode?: 'polish' | 'expand' | 'shorten'
  /** 收到一块润写文本（逐字追加到正文框） */
  onMessage: (chunk: string) => void
  onDone?: () => void
  onError?: (message: string) => void
}

/** AI 润写（H5：fetch + ReadableStream + AbortController，SSE 流式） */
export function streamAiRewrite(options: StreamAiRewriteOptions): StreamController {
  const controller = new AbortController()
  let sseBuffer = ''
  let closed = false

  const url = `${AGENT_BASE_URL}/ai/rewrite/stream`
  const token = tokenStorage.getAccessToken()

  fetch(url, {
    method: 'POST',
    signal: controller.signal,
    headers: {
      'Content-Type': 'application/json',
      ...(token ? { Authorization: `Bearer ${token}` } : {})
    },
    body: JSON.stringify({ text: options.text, mode: options.mode ?? 'polish' })
  })
    .then(async (response) => {
      if (!response.ok || !response.body) {
        options.onError?.(`润写请求失败（HTTP ${response.status}）`)
        return
      }

      const reader = response.body.getReader()
      const decoder = new TextDecoder()

      for (;;) {
        const { done, value } = await reader.read()
        if (done || closed) {
          break
        }
        sseBuffer += decoder.decode(value, { stream: true }).replace(/\r\n/g, '\n')
        sseBuffer = parseSseBuffer(sseBuffer, (event, dataText) => {
          if (event === 'done') {
            options.onDone?.()
            return
          }
          if (event === 'error') {
            options.onError?.(dataText || '润写请求失败')
            return
          }
          if (dataText) {
            options.onMessage(dataText)
          }
        })
      }
    })
    .catch((error: unknown) => {
      if (closed) {
        return
      }
      if (error instanceof DOMException && error.name === 'AbortError') {
        return
      }
      options.onError?.(error instanceof Error ? error.message : '网络异常，请稍后重试')
    })

  return {
    close() {
      closed = true
      controller.abort()
    }
  }
}
