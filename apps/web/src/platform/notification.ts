import { isNative } from './detect'

/**
 * 本地通知抽象（B0 只落骨架；@capacitor/local-notifications 原生分支在 B2 批次接入）。
 * Web 分支无实现（返回 false / no-op），页面据此隐藏入口或降级为站内信。
 */

/** 原生环境申请通知权限并排期；返回是否排期成功。B2 接入前恒 false。 */
export async function scheduleLocalReminders(): Promise<boolean> {
  if (!isNative()) {
    return false
  }
  // TODO(B2): @capacitor/local-notifications 申请权限 + 按提醒设置排期未来 7 天
  return false
}

/** 取消全部本地通知（退出登录时调用）。 */
export async function cancelLocalReminders(): Promise<void> {
  if (!isNative()) {
    return
  }
  // TODO(B2): LocalNotifications.cancel + removeAllListeners
}
