import { ref } from 'vue'

/**
 * 全局「记一笔」底部弹窗的共享状态。
 *
 * 弹窗组件 `LedgerEntrySheet` 挂在 App.vue（全局单例），任何页面 / 组件
 * （首页快捷入口、底部 tabbar 中间按钮、记账页流水行）都通过这里打开它，
 * 在「当前页面之上」弹出，而不是跳转到独立路由——从而保留底层页面层级。
 *
 * `savedTick` 在每次保存成功后自增，关心数据的页面 watch 它来刷新列表/统计。
 */
const show = ref(false)
const entryId = ref<string>('')
const savedTick = ref(0)

export function useLedgerSheet() {
  /** 打开弹窗；传入 id 为编辑已有流水，不传为记一笔 */
  function openLedgerSheet(id: string | number = ''): void {
    entryId.value = id === 0 || id ? String(id) : ''
    show.value = true
  }

  function closeLedgerSheet(): void {
    show.value = false
  }

  function notifySaved(): void {
    savedTick.value += 1
  }

  return { show, entryId, savedTick, openLedgerSheet, closeLedgerSheet, notifySaved }
}
