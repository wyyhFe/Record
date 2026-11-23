/**
 * 主进程（electron-vite 标准结构 src/main）。
 *
 * 开发态：加载 ELECTRON_RENDERER_URL（vite dev server，带 HMR + /api 代理）。
 * 生产态：主进程内起一个静态 HTTP 服务器托管 out/renderer/（Origin = http://127.0.0.1:PORT，
 *          命中后端已允许的 CORS 模式 http://127.0.0.1:*，故生产态也不需要后端改 CORS）。
 *
 * 附加能力：
 *  - 任务栏标识（app.setAppUserModelId）：Windows 任务栏正确归组 + 图标
 *  - 系统托盘（Tray）：主窗口关闭后应用可驻留，托盘可重开主界面 / 开关桌面组件 / 退出
 *  - 桌面组件（Widget）：独立 frameless + 透明 + 置顶窗口，挂载到桌面，
 *    显示日期 / 天气 / 短句 / 打卡，可拖动，位置持久化，设置页可开关
 */
import { app, BrowserWindow, Menu, Tray, screen, shell, ipcMain } from 'electron'
import { join } from 'node:path'
import http from 'node:http'
import fs from 'node:fs'

/** 生产态静态服务器端口（固定，避免每次启动变化导致 Origin 漂移） */
const STATIC_PORT = 5175
/** 桌面组件窗口尺寸 */
const WIDGET_WIDTH = 320
const WIDGET_HEIGHT = 430

let staticServer: http.Server | null = null
let mainWindow: BrowserWindow | null = null
let widgetWindow: BrowserWindow | null = null
let tray: Tray | null = null
let isQuitting = false

/** 桌面组件配置（userData/widget-config.json） */
interface WidgetConfig {
  enabled: boolean
  x?: number
  y?: number
}

let widgetConfig: WidgetConfig = { enabled: true }

/** 等待服务器真正开始监听（listen 是异步的，避免 loadURL 抢在绑定前连接被拒） */
function listen(server: http.Server, port: number, host: string): Promise<void> {
  return new Promise((resolve, reject) => {
    server.once('error', reject)
    server.listen(port, host, () => resolve())
  })
}

/** 简单静态文件服务器：只服务 out/renderer/，SPA 回退 index.html */
async function startStaticServer(): Promise<void> {
  const distRoot = join(__dirname, '..', 'renderer')
  staticServer = http.createServer((req, res) => {
    const urlPath = decodeURIComponent((req.url || '/').split('?')[0])
    let filePath = join(distRoot, urlPath)
    // 防目录穿越
    if (!filePath.startsWith(distRoot)) {
      res.writeHead(403)
      res.end('Forbidden')
      return
    }
    if (!fs.existsSync(filePath) || fs.statSync(filePath).isDirectory()) {
      filePath = join(distRoot, 'index.html')
    }
    const ext = filePath.endsWith('.html') ? '.html' : filePath.slice(filePath.lastIndexOf('.'))
    const mime: Record<string, string> = {
      '.html': 'text/html; charset=utf-8',
      '.js': 'text/javascript; charset=utf-8',
      '.mjs': 'text/javascript; charset=utf-8',
      '.css': 'text/css; charset=utf-8',
      '.svg': 'image/svg+xml',
      '.ico': 'image/x-icon',
      '.png': 'image/png',
      '.jpg': 'image/jpeg',
      '.json': 'application/json; charset=utf-8',
      '.woff': 'font/woff',
      '.woff2': 'font/woff2'
    }
    res.writeHead(200, { 'Content-Type': mime[ext] || 'application/octet-stream' })
    fs.createReadStream(filePath).pipe(res)
  })
  return listen(staticServer, STATIC_PORT, '127.0.0.1')
}

/* =========================================================================
 * 桌面组件配置持久化（userData/widget-config.json）
 * ========================================================================= */
function configPath(): string {
  return join(app.getPath('userData'), 'widget-config.json')
}

function loadWidgetConfig(): WidgetConfig {
  try {
    const raw = fs.readFileSync(configPath(), 'utf-8')
    const parsed = JSON.parse(raw) as Partial<WidgetConfig>
    return { enabled: parsed.enabled !== false, x: parsed.x, y: parsed.y }
  } catch {
    return { enabled: true }
  }
}

function saveWidgetConfig(): void {
  try {
    fs.mkdirSync(app.getPath('userData'), { recursive: true })
    fs.writeFileSync(configPath(), JSON.stringify(widgetConfig), 'utf-8')
  } catch {
    // 配置写失败不阻塞主流程
  }
}

/* =========================================================================
 * 主窗口
 * ========================================================================= */
async function createMainWindow(): Promise<void> {
  mainWindow = new BrowserWindow({
    width: 1440,
    height: 900,
    minWidth: 1120,
    minHeight: 720,
    show: false,
    autoHideMenuBar: true,
    title: 'Life Record',
    // 用系统原生窗口控制按钮（最小化/最大化/关闭由 Windows 绘制）
    titleBarStyle: 'hidden',
    titleBarOverlay: {
      color: '#ffffff',
      symbolColor: '#5a5e6b',
      height: 44
    },
    webPreferences: {
      preload: join(__dirname, '..', 'preload', 'index.mjs'),
      contextIsolation: true,
      nodeIntegration: false,
      sandbox: false
    }
  })

  mainWindow.once('ready-to-show', () => mainWindow?.show())

  mainWindow.webContents.setWindowOpenHandler(({ url }) => {
    shell.openExternal(url)
    return { action: 'deny' }
  })

  const devServerUrl = process.env.ELECTRON_RENDERER_URL
  if (devServerUrl) {
    mainWindow.loadURL(devServerUrl)
  } else {
    await startStaticServer()
    await mainWindow.loadURL(`http://127.0.0.1:${STATIC_PORT}/`)
  }

  // 关闭主窗口 = 最小化到托盘（成熟桌面产品标准行为）；托盘右键「退出」才真正退出
  mainWindow.on('close', (event) => {
    if (!isQuitting) {
      event.preventDefault()
      mainWindow?.hide()
      // 若尚未创建托盘，确保托盘存在（否则隐藏后无法找回窗口）
      if (!tray) createTray()
    }
  })
  mainWindow.on('closed', () => {
    mainWindow = null
  })

  mainWindow.webContents.on('before-input-event', (_event, input) => {
    if (input.type === 'keyDown' && input.key === 'F12') {
      mainWindow?.webContents.toggleDevTools()
    }
  })
}

/* =========================================================================
 * 桌面组件窗口（frameless + 透明 + 置顶，挂载到桌面）
 * ========================================================================= */
function widgetUrl(): string {
  const devServerUrl = process.env.ELECTRON_RENDERER_URL
  return devServerUrl ? `${devServerUrl}/widget` : `http://127.0.0.1:${STATIC_PORT}/widget`
}

function createWidgetWindow(): void {
  if (widgetWindow) {
    widgetWindow.show()
    return
  }

  const { workArea } = screen.getPrimaryDisplay()
  const x = widgetConfig.x ?? workArea.x + workArea.width - WIDGET_WIDTH - 24
  const y = widgetConfig.y ?? workArea.y + 24

  widgetWindow = new BrowserWindow({
    width: WIDGET_WIDTH,
    height: WIDGET_HEIGHT,
    x,
    y,
    show: false,
    frame: false,
    transparent: true,
    roundedCorners: false,
    backgroundColor: '#00000000',
    resizable: false,
    movable: true,
    minimizable: false,
    maximizable: false,
    fullscreenable: false,
    skipTaskbar: true,
    alwaysOnTop: true,
    hasShadow: false,
    title: 'Life Record · 桌面组件',
    webPreferences: {
      preload: join(__dirname, '..', 'preload', 'index.mjs'),
      contextIsolation: true,
      nodeIntegration: false,
      sandbox: false
    }
  })

  widgetWindow.setAlwaysOnTop(true, 'floating')
  widgetWindow.once('ready-to-show', () => widgetWindow?.show())
  widgetWindow.loadURL(widgetUrl())

  // 拖动结束持久化位置
  let moveTimer: NodeJS.Timeout | null = null
  widgetWindow.on('move', () => {
    if (moveTimer) clearTimeout(moveTimer)
    moveTimer = setTimeout(() => {
      if (!widgetWindow) return
      const [wx, wy] = widgetWindow.getPosition()
      widgetConfig.x = wx
      widgetConfig.y = wy
      saveWidgetConfig()
    }, 400)
  })

  widgetWindow.on('closed', () => {
    widgetWindow = null
  })
}

function destroyWidgetWindow(): void {
  if (widgetWindow) {
    widgetWindow.destroy()
    widgetWindow = null
  }
}

function setWidgetEnabled(enabled: boolean): void {
  widgetConfig.enabled = enabled
  saveWidgetConfig()
  if (enabled) {
    createWidgetWindow()
  } else {
    destroyWidgetWindow()
  }
}

/* =========================================================================
 * 系统托盘（主窗口关闭后应用驻留；也可重开 / 退出）
 * ========================================================================= */
function trayIconPath(): string {
  // 打包后 extraResources 把 build/icon.png 拷到 resources/；开发态用项目根 build/
  return app.isPackaged
    ? join(process.resourcesPath, 'icon.png')
    : join(__dirname, '..', '..', 'build', 'icon.png')
}

function createTray(): void {
  try {
    tray = new Tray(trayIconPath())
  } catch (err) {
    // 图标加载失败时退化为无托盘（仍可正常使用），但记录原因便于排查
    console.error('[tray] createTray failed:', err)
    tray = null
    return
  }

  const rebuildMenu = (): void => {
    const menu = Menu.buildFromTemplate([
      {
        label: '打开 Life Record',
        click: () => {
          if (mainWindow) {
            mainWindow.show()
            mainWindow.focus()
          } else {
            void createMainWindow()
          }
        }
      },
      {
        label: '桌面组件',
        type: 'checkbox',
        checked: widgetConfig.enabled,
        click: (item) => setWidgetEnabled(item.checked)
      },
      { type: 'separator' },
      {
        label: '退出',
        click: () => {
          isQuitting = true
          tray?.destroy()
          tray = null
          app.quit()
        }
      }
    ])
    tray?.setContextMenu(menu)
  }

  rebuildMenu()
  tray.setToolTip('Life Record')
  tray.on('click', () => {
    if (mainWindow) {
      mainWindow.show()
      mainWindow.focus()
    } else {
      void createMainWindow()
    }
  })
}

/* =========================================================================
 * IPC（桌面组件 / 托盘 与渲染进程通信）
 * ========================================================================= */
function registerIpc(): void {
  ipcMain.handle('window:set-titlebar', (_event, opts: { color: string; symbolColor: string }) => {
    mainWindow?.setTitleBarOverlay({
      color: opts.color,
      symbolColor: opts.symbolColor,
      height: 44
    })
  })

  ipcMain.handle('widget:get-enabled', () => widgetConfig.enabled)
  ipcMain.handle('widget:set-enabled', (_event, enabled: boolean) => {
    setWidgetEnabled(Boolean(enabled))
    return widgetConfig.enabled
  })
  ipcMain.handle('widget:open-main', () => {
    if (mainWindow) {
      mainWindow.show()
      mainWindow.focus()
    } else {
      void createMainWindow()
    }
  })
}

/* =========================================================================
 * 生命周期
 * ========================================================================= */
app.whenReady().then(() => {
  // Windows 任务栏正确归组（图标 + 应用名），需要与 appId 一致
  app.setAppUserModelId('com.recordlife.desktop')

  widgetConfig = loadWidgetConfig()
  registerIpc()
  void createMainWindow()

  if (widgetConfig.enabled) {
    createWidgetWindow()
  }
  createTray()

  app.on('activate', () => {
    if (BrowserWindow.getAllWindows().length === 0) void createMainWindow()
  })
})

app.on('window-all-closed', () => {
  // 驻留托盘策略：所有窗口关闭也不退出，由托盘「退出」真正结束进程
  // （macOS 惯例除外，其余平台统一驻留）
})

app.on('before-quit', () => {
  if (staticServer) {
    staticServer.close()
    staticServer = null
  }
  tray?.destroy()
  tray = null
})
