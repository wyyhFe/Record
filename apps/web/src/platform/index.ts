/**
 * 平台抽象层统一出口。
 *
 * 约定：页面/组件只从这里 import，不直接依赖 @capacitor/* 或浏览器专有 API；
 * 原生分支与 Web 降级分支都在本层内部消化，H5 页面代码无需按平台分叉。
 */
export { isNative, platformName } from './detect'
export { isSpeechSupported, startSpeechRecognition } from './speech'
export { takePhoto, type CapturedPhoto } from './camera'
export {
  cancelLocalReminders,
  isLocalNotificationSupported,
  scheduleLocalReminders,
  type LocalReminderPlan
} from './notification'
