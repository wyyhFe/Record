import { isNative } from './detect'

/**
 * 语音识别抽象：原生用系统 STT 插件，Web 用浏览器 SpeechRecognition。
 * 页面只调本模块，不感知平台差异。
 *
 * - 原生：@capacitor-community/speech-recognition（系统识别，免费、中文好）
 * - Web：Chrome/Edge 的 SpeechRecognition / webkitSpeechRecognition
 */

/** 最小化的浏览器 SpeechRecognition 类型（lib.dom 未内置，避免引入外部类型包） */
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

/** 当前环境是否可用语音输入（原生乐观返回，真实可用性在启动时校验） */
export function isSpeechSupported(): boolean {
  if (isNative()) {
    return true
  }
  return webRecognitionCtor() !== null
}

/** 停止函数：调用即结束本次识别 */
export type StopRecognition = () => void

/**
 * 开始一次语音识别（单轮，中文）。
 * @param onResult 识别到文本时回调
 * @param onEnd 识别结束（无论成败）
 * @param onError 识别失败（权限/网络/插件缺失），文案可直接展示
 * @returns 停止函数；环境不支持时返回 null
 */
export function startSpeechRecognition(
  onResult: (text: string) => void,
  onEnd?: () => void,
  onError?: (message: string) => void
): StopRecognition | null {
  if (isNative()) {
    return startNativeRecognition(onResult, onEnd, onError)
  }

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
  recognition.onerror = (event) => {
    const message = mapWebError(event.error)
    if (message) {
      onError?.(message)
    }
  }
  recognition.onend = () => onEnd?.()
  recognition.start()
  return () => recognition.stop()
}

/** 浏览器错误码 → 可读文案（aborted 是用户主动停止，不提示） */
function mapWebError(code: string): string {
  switch (code) {
    case 'not-allowed':
    case 'service-not-allowed':
      return '没有麦克风权限，请在浏览器设置里允许'
    case 'no-speech':
      return '没有听到声音，再试一次'
    case 'network':
      return '语音服务网络异常'
    case 'aborted':
      return ''
    default:
      return '语音识别失败，请重试'
  }
}

interface PluginListener {
  remove: () => Promise<void>
}

/**
 * 原生分支：动态 import 插件（H5 包体零负担）。
 * 结果通过 partialResults 事件推送；listeningState=stopped 表示识别结束。
 */
function startNativeRecognition(
  onResult: (text: string) => void,
  onEnd?: () => void,
  onError?: (message: string) => void
): StopRecognition | null {
  let partialListener: PluginListener | null = null
  let stateListener: PluginListener | null = null
  let finished = false

  const finish = (): void => {
    if (finished) {
      return
    }
    finished = true
    void partialListener?.remove()
    void stateListener?.remove()
    onEnd?.()
  }

  void (async () => {
    try {
      const { SpeechRecognition } = await import('@capacitor-community/speech-recognition')

      const available = await SpeechRecognition.available()
      if (!available.available) {
        onError?.('当前设备不支持语音识别')
        finish()
        return
      }

      const permission = await SpeechRecognition.requestPermissions()
      if (permission.speechRecognition !== 'granted') {
        onError?.('没有麦克风权限，请在系统设置里允许')
        finish()
        return
      }

      partialListener = await SpeechRecognition.addListener('partialResults', (data) => {
        const text = data.matches?.[0]
        if (text && text.trim()) {
          onResult(text.trim())
        }
      })
      stateListener = await SpeechRecognition.addListener('listeningState', (data) => {
        if (data.status === 'stopped') {
          finish()
        }
      })

      await SpeechRecognition.start({
        language: 'zh-CN',
        maxResults: 1,
        partialResults: true,
        popup: false
      })
    } catch {
      onError?.('语音识别启动失败')
      finish()
    }
  })()

  return () => {
    void (async () => {
      try {
        const { SpeechRecognition } = await import('@capacitor-community/speech-recognition')
        await SpeechRecognition.stop()
      } catch {
        // 插件不可用时忽略
      } finally {
        finish()
      }
    })()
  }
}
