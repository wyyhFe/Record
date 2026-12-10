/**
 * 面向用户的错误提示。
 *
 * 后端/三方返回的内容经常带技术细节（模型名、状态码、URL、异常栈），
 * 直接弹给用户既看不懂也没帮助。这里只放行「短、纯中文、无技术词」的业务提示，
 * 其余一律换成调用方给的兜底文案，保证用户看到的是「哪里失败 + 该怎么做」。
 */
const TECH_PATTERNS = [
  /exception/i,
  /error/i,
  /trace/i,
  /stack/i,
  /\b(null|undefined|timeout|failed|http|json|url|key|token|base)\b/i,
  /\b\d{3,5}\b/,
  /deepseek|openai|claude|gemini|qwen|ollama|glm|moonshot|sk-/i
];

export function userFacingError(raw: unknown, fallback: string): string {
  const text = typeof raw === "string" ? raw.trim() : "";
  if (!text) return fallback;
  // 太长的一律不展示
  if (text.length > 40) return fallback;
  // 至少要有一句中文，纯英文/代码片段不展示
  if (!/[一-龥]/.test(text)) return fallback;
  if (TECH_PATTERNS.some(pattern => pattern.test(text))) return fallback;
  return text;
}

/**
 * 统一的失败提示出口，带去重。
 *
 * 拦截器兜底和页面 catch 都会调它：同一句文案 1s 内只弹一次，
 * 避免「拦截器弹了、页面又弹一遍」的重复噪音。
 */
export function notifyUserError(
  raw: unknown,
  fallback: string,
  show: (text: string) => void
): void {
  const key = `${userFacingError(raw, fallback)}`;
  const now = Date.now();
  if (notifyUserError.lastText === key && now - notifyUserError.lastAt < 1000) {
    return;
  }
  notifyUserError.lastText = key;
  notifyUserError.lastAt = now;
  show(key);
}

/** 模块级去重状态（不暴露给外部） */
notifyUserError.lastText = "";
notifyUserError.lastAt = 0;
