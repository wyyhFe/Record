/// <reference types="vite/client" />

/** Electron preload 注入的窗口控制 API（已改为系统原生按钮，保留最小接口） */
interface DesktopWindowApi {
  /** 应用版本号 */
  version?: string
  /** 动态设置窗口按钮颜色（titleBarOverlay），认证页深色/业务页浅色 */
  setTitleBar?: (color: string, symbolColor: string) => Promise<void>
}

/** Electron preload 注入的桌面组件控制 API */
interface DesktopWidgetApi {
  /** 查询桌面组件是否启用 */
  getEnabled: () => Promise<boolean>
  /** 开关桌面组件（true 打开 / false 关闭），返回新状态 */
  setEnabled: (enabled: boolean) => Promise<boolean>
  /** 打开主窗口 */
  openMain: () => Promise<void>
}

interface Window {
  desktopWindow?: DesktopWindowApi
  desktopWidget?: DesktopWidgetApi
}