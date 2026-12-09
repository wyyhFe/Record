import { isNative } from './detect'

/**
 * 语音识别抽象（B0 只落 Web 分支骨架；原生插件分支在 B5 批次接入）。
 * 页面只调用本模块，不直接依赖浏览器 SpeechRecognition API 或 Capacitor 插件。
 *
 * - Web：Chrome/Edge 的 SpeechRecognition / webkitSpeechRecognition
 * - 原生：@capacitor-community/speech-recognition（B5 用动态 import 接入，H5 包体零负担）
 */

/** 最小化的浏览器 SpeechRecognition 类型（lib.dom 尚未内置，避免引入外部类型包） */
interface WebRecognition {
  lang: string
  interimResults: boolean
  continuous: boolean
  start: () => void
  stop: () => void
  onresult:
    | ((event: { resultIndex: number; results: ArrayLike<ArrayLike<{ transcript: string }>> }) => void)
    | null
  onerror: ((event: { error: string }) => void) | null
  onend: (() => void) | null
}

type WebRecognitionCtor = new () => WebRecognition

function webRecognitionCtor(): WebRecognitionCtor | null {
  const w = window as unknown as {
    SpeechRecognition?: WebRecognitionCtor
    webkitSpeechRecognition?: WebRecognitionCtor
  }
  return w.SpeechRecognition ?? w.webkitSpeechRecognition ?? null
}

/** 当前环境是否可用语音输入（原生插件分支在 B5 接入前，原生环境暂返回 false） */
export function isSpeechSupported(): boolean {
  if (isNative()) {
    // TODO(B5): 接线 @capacitor-community/speech-recognition 后改为检测插件可用性
    return false
  }
  return webRecognitionCtor() !== null
}

/**
 * 开始一次语音识别（单轮，中文）。返回停止函数；环境不支持返回 null。
 * @param onResult 识别到最终文本时回调（已 trim）
 * @param onEnd 识别结束（无论成败）时回调
 */
export function startSpeechRecognition(
  onResult: (text: string) => void,
  onEnd?: () => void
): (() => void) | null {
  const Ctor = webRecognitionCtor()
  if (!Ctor) {
    return null
  }
  const recognition = new Ctor()
  recognition.lang = 'zh-CN'
  recognition.interimResults = false
  recognition.continuous = false
  recognition.onresult = (event) => {
    let text = ''
    for (let i = event.resultIndex; i < event.results.length; i += 1) {
      text += event.results[i][0].transcript
    }
    if (text.trim()) {
      onResult(text.trim())
    }
  }
  recognition.onend = () => onEnd?.()
  recognition.start()
  return () => recognition.stop()
}
