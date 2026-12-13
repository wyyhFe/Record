import { ref } from 'vue'
import type { Ref } from 'vue'

import type { Pagination } from '@/types/api'

export interface UsePagingOptions {
  /** 首屏自动加载（默认 true） */
  immediate?: boolean
  /** 每页条数（默认 10） */
  size?: number
}

/**
 * 通用分页列表加载器（van-list + van-pull-refresh 配套）。
 * fetcher 只管按页取数；items/finished/loading/error 由这里维护。
 */
export function usePaging<T>(
  fetcher: (page: number, size: number) => Promise<Pagination<T>>,
  options: UsePagingOptions = {}
) {
  // 列表元素会被就地修改（如消息 readFlag），必须保持深层响应式；
  // 泛型 T 经 ref 会被 Vue 3.5 深度解包成 UnwrapRefSimple<T>，与调用方声明的 T[] 不符，
  // 用 as Ref<T[]> 收窄（写入方只有本文件，只做整批赋值与就地改元素，类型安全）。
  const items = ref<T[]>([]) as Ref<T[]>
  const loading = ref(false)
  const finished = ref(false)
  const error = ref(false)
  const refreshing = ref(false)
  const page = ref(0)
  const size = options.size ?? 10

  async function loadMore(): Promise<void> {
    if (loading.value || finished.value) {
      return
    }
    loading.value = true
    error.value = false
    try {
      const next = page.value + 1
      const result = await fetcher(next, size)
      const records = result.list ?? []
      items.value = next === 1 ? records : [...items.value, ...records]
      page.value = next
      // total 条数不足一整页即到底（后端 PageResult total 语义）
      finished.value = items.value.length >= result.total || records.length < size
    } catch {
      error.value = true
    } finally {
      loading.value = false
      refreshing.value = false
    }
  }

  async function refresh(): Promise<void> {
    // 下拉刷新：先置 refreshing=true（van-pull-refresh 受控），再从第一页重拉。
    // loadMore 的 finally 会把 loading/refreshing 复位，指示器正常收起。
    refreshing.value = true
    page.value = 0
    finished.value = false
    await loadMore()
  }

  /** 条件变化（筛选/关键词）后从第一页重拉 */
  function reset(): void {
    items.value = []
    page.value = 0
    finished.value = false
    error.value = false
    loading.value = false // 清掉上一次可能遗留的 loading，避免骨架屏卡住
    void loadMore()
  }

  if (options.immediate !== false) {
    void loadMore()
  }

  return { items, loading, finished, error, refreshing, loadMore, refresh, reset }
}
