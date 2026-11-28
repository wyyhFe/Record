# apps/web/AGENTS.md — H5 用户端（AI 代理细则）

> 通用规则、红线、命令速查在根 [AGENTS.md](../../AGENTS.md)；前端代码生成规范见 fe-codegen skill。本文件只放 web 特有的内容。

## 改代码前

- **请求必须走封装层**：一律 `src/api/<域>.ts` + `request.ts`，禁止裸 fetch/axios 散落。
- **响应式**：聊天流式渲染必须用 `reactive<ChatLine>`（普通对象绕过 proxy 不触发更新——历史 bug）；事件处理函数命名 onXxx。
- **SSE**：`api/ai.ts` 的 `parseSseBuffer` 是帧解析唯一入口；帧协议见 [apps/agent/AGENTS.md](../agent/AGENTS.md)。改协议先改 specs 契约节。
- **设计 token**：颜色/圆角/阴影/间距用 `styles/app.css` CSS 变量（`--tint-indigo` 不是 `--color-tint-indigo`）；新组件样式隔离（scoped / module）。
- **TS 强类型**：领域类型集中在 `types/domain.ts`；单文件 ≤300 行；禁止 `as any`。
- **组件复用**：优先查 `components/ui/`（AppButton/LineIcon/EmojiPickerPopup/ScrollTopFab…）再新建。
- **navbar**：`AppNavbar.vue` 已带滚动分割（app-navbar--scrolled + box-shadow）；新页面别重复实现。

## 已知坑

- vite proxy `/agent` 必须 `compress:false`，否则 SSE 爆发输出。
- 手机号登录预填在登录页（skip-worktree 文件），提交前确认未包含。
- 移动端适配用 Vant 组件 + viewport 单位；safe-area 用 `env(safe-area-inset-bottom)`（输入条已处理）。
- chrome-devtools 调试时页面 URL 可能漂移（跳 / 或 /profile），每次 DOM 探测前核对 `location.href`。

## 验证

```bash
npm run type-check   # vue-tsc 全量类型检查（每次改完必跑）
```

本地 dev：vite 13000，`/api→18080`、`/agent→18100`（需 Java/agent 本地先起）。
