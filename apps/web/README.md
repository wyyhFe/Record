# apps/web — H5 用户端

> Vue 3.5 · Vite 7 · Vant 4 · TypeScript。移动端 H5（记账/日记/打卡/纪念日/AI 助手/知识库）。

## 快速开始

```bash
npm ci
npm run dev          # vite 13000；/api → 127.0.0.1:18080，/agent → 127.0.0.1:18100（compress:false）
npm run type-check   # vue-tsc，改完必跑
npm run build        # 生产构建
```

生产构建产物 `dist/`，nginx 托管；`.env.production` 按 recordlife.top 同源方案配置。

## 目录结构

```
apps/web/src/
├── api/               # 请求封装层（request.ts 封装 + 每域一个模块）
│   ├── request.ts     # axios 实例 / token 注入 / 统一错误
│   ├── ai.ts          # AI（streamAiChat + parseSseBuffer SSE 解析）
│   └── diary.ts / ledger.ts / checkin.ts / memorial.ts / tag.ts / …（每域一个）
├── views/             # 页面（按业务域分包）
│   ├── home/          # 首页（自己的 header）
│   ├── ai/            # AI 助手（聊天/会话抽屉/模型设置/账单分析详情）
│   ├── diary/         # 日记（列表/编辑/详情）
│   ├── ledger/        # 账本（月度/账单）
│   ├── checkin/       # 打卡
│   ├── memorial/      # 纪念日
│   ├── memory/        # 那年今日
│   ├── discover/      # 大厅
│   ├── notifications/ # 通知
│   ├── profile/       # 我的（资料/编辑/标签/名片/回收站/提醒/绑定/设备）
│   ├── account/       # 账号安全
│   └── auth/          # 登录（手机号/GitHub OAuth 回调）
├── components/        # 组件（ai/ ledger/ ui/ 三个域）
├── composables/       # useAsyncTask / useDailyInfo / useGreeting / useLedgerSheet / usePaging
├── stores/            # Pinia（auth.ts）
├── router/            # 路由
├── styles/            # 设计 token（app.css：--tint-indigo 等色板/圆角/阴影）
├── types/             # domain.ts 领域类型
├── config/ constants/ utils/
```

## 约定

- **请求必须走封装层**：一律 `src/api/*` + `request.ts`，禁止裸 fetch。
- **设计 token**：颜色/圆角/阴影用 `styles/app.css` 的 CSS 变量（如 `--tint-indigo`、`--primary-gradient`），别硬编码。
- **TS 强类型**：领域对象定义在 `types/domain.ts`；单文件 ≤300 行；样式隔离。
- **SSE**：`api/ai.ts` parseSseBuffer 解析帧（message/reasoning/tool_call/tool_result/error），聊天渲染用 reactive ChatLine（防响应性丢失）。
- **skip-worktree**：登录页预填凭据本地保留，永不提交。

## 细则

AI 编码代理工作方式见 [AGENTS.md](./AGENTS.md)；前端代码生成规范见 fe-codegen skill。
