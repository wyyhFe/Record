import { ref } from 'vue'

/**
 * 全局请求 loading 状态（由 GlobalLoadingBar.vue 驱动顶部进度条）。
 *
 * - 计数式：并发请求只显示一条进度条，最后一个完成即隐藏。
 * - 防闪烁：请求快于 delayMs 时不闪现（避免快速接口抖动），
 *   延迟逻辑在 GlobalLoadingBar.vue（组件持有 timer），这里只维护计数。
 * - 每请求可用 axios config.skipLoadingBar 单独跳过。
 */
export const loadingBar = {
  /** 进行中请求数 */
  pending: ref(0),

  start(): void {
    this.pending.value += 1
  },

  done(): void {
    this.pending.value = Math.max(0, this.pending.value - 1)
  }
}

export type LoadingBar = typeof loadingBar
