/**
 * 预加载脚本（electron-vite 标准结构 src/preload）。
 * 暴露最小安全的 IPC API 给渲染进程：
 *  - desktopWindow.version：应用版本号（关于/设置页展示）
 *  - desktopWidget.getEnabled / setEnabled / openMain：桌面组件控制
 */
import { contextBridge, ipcRenderer } from 'electron'

contextBridge.exposeInMainWorld('desktopWindow', {
  version: process.env.npm_package_version ?? undefined,
  setTitleBar: (color: string, symbolColor: string): Promise<void> =>
    ipcRenderer.invoke('window:set-titlebar', { color, symbolColor })
})

contextBridge.exposeInMainWorld('desktopWidget', {
  getEnabled: (): Promise<boolean> => ipcRenderer.invoke('widget:get-enabled'),
  setEnabled: (enabled: boolean): Promise<boolean> =>
    ipcRenderer.invoke('widget:set-enabled', enabled),
  openMain: (): Promise<void> => ipcRenderer.invoke('widget:open-main')
})