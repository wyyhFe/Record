import { isNative } from './detect'

/**
 * 本地通知抽象（原生 @capacitor/local-notifications；Web 无实现）。
 *
 * 用途：App 端把「提醒设置」排成系统本地通知（离线也能响），
 * 不依赖服务端定时任务；H5 侧返回 false，页面据此隐藏相关入口或降级为站内信。
 *
 * 注意：Android 13+ 需要 POST_NOTIFICATIONS 运行时权限（插件自动申请）；
 * 排期只覆盖未来 7 天，App 每次启动重新排期（Capacitor 本地通知的固有局限，
 * 对比远程推送，换来零服务端成本）。
 */

/** 提醒计划：与后端 ReminderSetting 对齐的四类时点 */
export interface LocalReminderPlan {
  /** 唯一 ID（供取消/去重） */
  id: number
  title: string
  body: string
  /** 24 小时制时:分，如 "22:00" */
  time: string
}

/** 本地通知是否可用（原生且插件已安装） */
export function isLocalNotificationSupported(): boolean {
  return isNative()
}

/**
 * 按提醒设置排期未来 7 天的本地通知。
 * @returns 是否排期成功（Web 环境恒 false）
 */
export async function scheduleLocalReminders(plans: LocalReminderPlan[]): Promise<boolean> {
  if (!isNative() || plans.length === 0) {
    return false
  }
  try {
    const { LocalNotifications } = await import('@capacitor/local-notifications')
    const permission = await LocalNotifications.requestPermissions()
    if (permission.display !== 'granted') {
      return false
    }

    // 先清掉旧排期，避免重复叠加（排期 ID 是 plan.id*10+dayOffset，只能按 pending 全量取消）
    const pending = await LocalNotifications.getPending()
    if (pending.notifications.length > 0) {
      await LocalNotifications.cancel({ notifications: pending.notifications })
    }

    const notifications = plans
      .flatMap((plan) => {
        const [hour, minute] = plan.time.split(':').map(Number)
        return Array.from({ length: 7 }, (_, dayOffset) => {
          const at = new Date()
          at.setDate(at.getDate() + dayOffset)
          at.setHours(hour, minute, 0, 0)
          // 今天该时点已过则跳过（明天再排）
          return at.getTime() > Date.now()
            ? {
                id: plan.id * 10 + dayOffset,
                title: plan.title,
                body: plan.body,
                schedule: { at },
                smallIcon: 'ic_stat_icon_config_sample'
              }
            : null
        })
      })
      .filter((item): item is NonNullable<typeof item> => item !== null)

    if (notifications.length === 0) {
      return false
    }
    await LocalNotifications.schedule({ notifications })
    return true
  } catch {
    // 插件缺失/权限拒绝/平台不支持都当作"不可用"，不影响主流程
    return false
  }
}

/** 取消全部本地通知（退出登录时调用）。 */
export async function cancelLocalReminders(): Promise<void> {
  if (!isNative()) {
    return
  }
  try {
    const { LocalNotifications } = await import('@capacitor/local-notifications')
    const pending = await LocalNotifications.getPending()
    if (pending.notifications.length > 0) {
      await LocalNotifications.cancel({ notifications: pending.notifications })
    }
  } catch {
    // 忽略：插件不可用时无需处理
  }
}
