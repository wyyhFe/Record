import type { CapacitorConfig } from '@capacitor/cli'

/**
 * Capacitor Android 壳配置（H5 一口打包，原生能力走 src/platform 抽象层）。
 *
 * 关键约定：
 * - webDir 指向 vite 产物 dist/；打包命令 `npm run cap:sync`（vite build --mode capacitor + cap sync）。
 * - server.androidScheme='https'：WebView origin 为 https://localhost，
 *   后端 CORS 需放行该来源；**不要**把 hostname 改成本地开发域名/线上域名——
 *   Capacitor 本地 server 会占用该 host，可能把指向同域名的真实 API 请求截走。
 * - allowNavigation：外链用系统浏览器打开，不在 WebView 里跳走。
 */
const config: CapacitorConfig = {
  appId: 'top.recordlife.app',
  appName: 'LifeRecord',
  webDir: 'dist',
  server: {
    androidScheme: 'https'
  },
  android: {
    allowMixedContent: false
  }
}

export default config
