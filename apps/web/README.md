# apps/web — H5 用户端

> Vue 3.5 · Vite 7 · Vant 4 · TypeScript。移动端 H5：日记、打卡、纪念日、那年今日、足迹、AI 助手、公开日记、我的/设置。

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
│   └── diary.ts / checkin.ts / memorial.ts / tag.ts / …（每域一个）
├── views/             # 页面（按业务域分包）
│   ├── home/          # 首页（自己的 header）
│   ├── ai/            # AI 助手（聊天/会话抽屉/模型设置）
│   ├── diary/         # 日记（列表/编辑/详情）
│   ├── checkin/       # 打卡（首页/新建/记录/勋章）
│   ├── memorial/      # 纪念日
│   ├── memory/        # 那年今日
│   ├── map/           # 足迹地图
│   ├── discover/      # 公开日记（极简公开流，访客可看）
│   ├── notifications/ # 通知
│   ├── profile/       # 我的（资料/编辑/标签/回收站）
│   ├── account/       # 设置（提醒/绑定/设备/密码）
│   └── auth/          # 登录（手机号/GitHub OAuth 回调）
├── components/        # 组件（ai/ ui/ 两个域）
├── composables/       # useAsyncTask / useDailyInfo / useGreeting / usePaging
├── stores/            # Pinia（auth.ts）
├── router/            # 路由
├── styles/            # 设计 token（app.css：--tint-indigo 等色板/圆角/阴影）
├── types/             # domain.ts 领域类型
├── config/ constants/ utils/
```

## 页面地图

| 路由                                                                   | 页面                          | 说明                                                 |
| ---------------------------------------------------------------------- | ----------------------------- | ---------------------------------------------------- |
| `/`                                                                    | 今天                          | 问候、天气短句、快捷入口、最近记录、纪念日           |
| `/diary`                                                               | 日记                          | 时间线、搜索、私密/公开筛选                          |
| `/diary/edit` · `/diary/detail/:id`                                    | 写日记 / 详情                 | AI 润写、标签、图片、位置、天气/心情、点赞/评论/分享 |
| `/checkin`                                                             | 打卡                          | 日历热力、任务打卡、连续/最佳统计                    |
| `/checkin/edit` · `/checkin/history` · `/checkin/medals`               | 新建任务 / 打卡记录 / 勋章墙  | 日明细、补卡、勋章收集进度                           |
| `/memorial` · `/memorial/edit`                                         | 纪念日                        | 倒计时、每年重复                                     |
| `/memory`                                                              | 那年今日                      | 选日期看往年同日记录                                 |
| `/map`                                                                 | 足迹                          | 地图聚合、筛选、照片查看                             |
| `/discover`                                                            | 公开日记                      | 访客可读的单一时间线                                 |
| `/notifications`                                                       | 通知                          | 未读/全部、标记已读                                  |
| `/profile`                                                             | 我的                          | 资料卡、记录入口、设置/通知入口                      |
| `/profile/edit` · `/profile/tags` · `/profile/recycle`                 | 编辑资料 / 标签管理 / 回收站  | —                                                    |
| `/account/security` · `/account/identities` · `/account/devices`       | 设置 / 账号绑定 / 登录设备    | 提醒开关并入设置                                     |
| `/ai` · `/ai/life-report` · `/ai/model-settings`                       | AI 助手 / 生活周报 / 模型设置 | SSE 流式、会话抽屉、周报/月报                        |
| `/login` `/register` `/forgot` `/auth/callback` `/auth/reset-password` | 认证                          | 手机号+密码、OAuth、找回密码                         |

## 约定

- **请求必须走封装层**：一律 `src/api/*` + `request.ts`，禁止裸 fetch。
- **设计 token**：颜色/圆角/阴影用 `styles/app.css` 的 CSS 变量（如 `--tint-indigo`、`--primary-gradient`），别硬编码。
- **TS 强类型**：领域对象定义在 `types/domain.ts`；单文件 ≤300 行；样式隔离。
- **SSE**：`api/ai.ts` parseSseBuffer 解析帧（message/reasoning/tool_call/tool_result/error），聊天渲染用 reactive ChatLine（防响应性丢失）。
- **访客模式**：`/discover` 与公开日记详情不登录可看；点赞/评论提示登录；个人页面仍走登录跳转。
- **skip-worktree**：登录页预填凭据本地保留，永不提交。

## 细则

AI 编码代理工作方式见 [AGENTS.md](./AGENTS.md)；前端功能文档见 [`docs/功能汇总清单.md`](./docs/功能汇总清单.md) 与 [`docs/功能闭环清单.md`](./docs/功能闭环清单.md)。
