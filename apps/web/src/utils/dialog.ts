import { showConfirmDialog } from 'vant'

/**
 * 确认弹窗统一封装（Vant Dialog 的薄壳）：
 * 返回 true/false，调用方不再各自处理 cancel reject。
 */
export async function confirmAction(options: {
  title: string
  message: string
  confirmText?: string
  cancelText?: string
  danger?: boolean
}): Promise<boolean> {
  try {
    await showConfirmDialog({
      title: options.title,
      message: options.message,
      confirmButtonText: options.confirmText ?? '确定',
      cancelButtonText: options.cancelText ?? '取消',
      confirmButtonColor: options.danger ? '#ff3b30' : undefined
    })
    return true
  } catch {
    return false
  }
}
