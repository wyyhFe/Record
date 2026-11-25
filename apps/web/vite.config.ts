import { fileURLToPath, URL } from 'node:url'

import vue from '@vitejs/plugin-vue'
import { defineConfig } from 'vite'

export default defineConfig({
  plugins: [vue()],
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
        changeOrigin: true
      }
    }
  }
})
