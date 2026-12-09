import { fileURLToPath, URL } from 'node:url'
import type { ProxyOptions } from 'vite'

import vue from '@vitejs/plugin-vue'
import { defineConfig } from 'vite'
import { VitePWA } from 'vite-plugin-pwa'

export default defineConfig({
  plugins: [
    vue(),
    VitePWA({
      registerType: 'autoUpdate',
      includeAssets: ['favicon.ico', 'apple-touch-icon-180x180.png', 'logo.svg'],
      manifest: {
        name: 'Life Record',
        short_name: 'Life Record',
        description: '记录生活：日记 / 打卡 / 记账 / 纪念日',
        lang: 'zh-CN',
        theme_color: '#BF7B5E',
        background_color: '#ffffff',
        display: 'standalone',
        start_url: '/',
        icons: [
          { src: 'pwa-64x64.png', sizes: '64x64', type: 'image/png' },
          { src: 'pwa-192x192.png', sizes: '192x192', type: 'image/png' },
          { src: 'pwa-512x512.png', sizes: '512x512', type: 'image/png' },
          {
            src: 'maskable-icon-512x512.png',
            sizes: '512x512',
            type: 'image/png',
            purpose: 'maskable'
          }
        ]
      },
      workbox: {
        globPatterns: ['**/*.{js,css,html,svg,png,ico,woff2}'],
        navigateFallback: '/index.html'
      }
    })
  ],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url))
    }
  },
  server: {
    // 对齐生产端口记忆（compose：web 13000 / admin 18848 / server 宿主 18080）
    port: 13000,
    // 开发期把 /api 代理到本地后端（本地 Spring Boot 仍是 8080），避免本地联调 CORS
    proxy: {
      '/api': {
        target: 'http://127.0.0.1:18080',
        changeOrigin: true
      },
      // AI 域（Python agent）走 /agent，本地 agent 宿主端口 18100
      '/agent': {
        target: 'http://127.0.0.1:18100',
        changeOrigin: true,
        // SSE（聊天/润写流式）必须关掉代理压缩：http-proxy 默认可能缓冲响应体，
        // 导致 event:error / event:message 帧不实时 flush，前端收到空流、弹窗丢失。
        compress: false
      } as ProxyOptions & { compress?: boolean }
    }
  }
})
