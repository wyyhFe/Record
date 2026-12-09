/**
 * 运行环境探测（零依赖）：不 import @capacitor/core，避免 H5 包体无谓加载。
 * Capacitor 原生运行时会在 WebView 注入 window.Capacitor 全局对象；H5 浏览器没有。
 */
interface CapacitorGlobal {
  isNativePlatform?: () => boolean
  getPlatform?: () => string
}

function capacitorGlobal(): CapacitorGlobal | undefined {
  return (window as unknown as { Capacitor?: CapacitorGlobal }).Capacitor
}

/** 是否运行在 Capacitor 原生壳内（Android/iOS）；H5 浏览器返回 false */
export function isNative(): boolean {
  return capacitorGlobal()?.isNativePlatform?.() === true
}

/** 平台标识：android / ios / web */
export function platformName(): 'android' | 'ios' | 'web' {
  if (!isNative()) {
    return 'web'
  }
  const platform = capacitorGlobal()?.getPlatform?.() ?? ''
  return platform === 'android' || platform === 'ios' ? platform : 'web'
}
