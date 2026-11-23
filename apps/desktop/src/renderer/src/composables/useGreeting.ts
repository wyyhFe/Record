import { computed, ref } from 'vue'

/**
 * 问候语（首页 hero 区，按本地时间给早晚问候）。
 * 小程序端 useGreeting 的 Web 版。
 */
export function useGreeting() {
  const hour = new Date().getHours()
  const text = computed(() => {
    if (hour < 5) return '夜深了'
    if (hour < 9) return '早上好'
    if (hour < 12) return '上午好'
    if (hour < 14) return '中午好'
    if (hour < 18) return '下午好'
    if (hour < 23) return '晚上好'
    return '夜深了'
  })
  return { text, hour: ref(hour) }
}
