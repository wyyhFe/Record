import { ref } from 'vue'
import { ElMessage } from 'element-plus'

export interface UseAsyncTaskOptions {
  /** 失败时是否自动提示（默认 true，PC 用 ElMessage） */
  toastError?: boolean
  /** 失败回调（自动提示之外的额外处理） */
  onError?: (error: unknown) => void
}

/**
 * 通用异步任务封装：loading 状态 + 错误兜底。
 * 提交类动作（保存/删除/打卡…）全站统一用它，页面不再散落 try/catch + alert。
 */
export function useAsyncTask<Args extends unknown[]>(
  task: (...args: Args) => Promise<unknown>,
  options: UseAsyncTaskOptions = {}
) {
  const loading = ref(false)

  async function run(...args: Args): Promise<boolean> {
    if (loading.value) {
      return false
    }
    loading.value = true
    try {
      await task(...args)
      return true
    } catch (error) {
      if (options.toastError !== false) {
        ElMessage.error(error instanceof Error ? error.message : '操作失败')
      }
      options.onError?.(error)
      return false
    } finally {
      loading.value = false
    }
  }

  return { loading, run }
}
