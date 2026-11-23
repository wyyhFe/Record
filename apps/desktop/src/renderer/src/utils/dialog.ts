/**
 * 确认弹窗（Element Plus MessageBox 实现，替代原生 window.confirm）。
 * 返回 true/false，调用方不再各自处理 cancel reject。
 */
import { ElMessageBox } from 'element-plus'

export async function confirmAction(options: {
  title: string
  message: string
  confirmText?: string
  cancelText?: string
  danger?: boolean
}): Promise<boolean> {
  try {
    await ElMessageBox.confirm(options.message, options.title, {
      confirmButtonText: options.confirmText || '确定',
      cancelButtonText: options.cancelText || '取消',
      type: options.danger ? 'warning' : 'info',
      confirmButtonClass: options.danger ? 'el-button--danger' : ''
    })
    return true
  } catch {
    return false
  }
}
