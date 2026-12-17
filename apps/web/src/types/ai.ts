/**
 * AI Agent 工具契约类型（对应 todos/agent/agent-integration-plan.md §6.1.2）
 *
 * B3 两个解析型工具的前端出参：
 * agent 在 SSE 文本中以 JSON 代码块（```ai_intent```）携带结构化意图，
 * 前端解析后渲染确认卡；用户确认后走普通 REST 建单（不经 agent 写库）。
 */

/** SSE 文本中携带意图 JSON 的围栏标记 */
export const AI_INTENT_FENCE = '```ai_intent'

/** 解析型工具：口语日记草稿（draft_diary 出参） */
export interface AiDiaryDraft {
  title: string
  body: string
  /** 建议标签名列表（前端按名字匹配已有标签，匹配不到的展示为待建） */
  suggestedTags?: string[]
  /** 心情建议（emoji 或文案，如"开心"） */
  moodHint?: string
}

/** 卡片动作：确认 / 取消 */
export interface AiCardConfirmEvent {
  action: 'confirm' | 'cancel'
}
