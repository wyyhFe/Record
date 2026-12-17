# Web（H5）端待办（apps/web）

> 方案与背景：
>
> - AI 能力完善方案：[docs/specs/ai-enhancement/spec.md](../../docs/specs/ai-enhancement/spec.md)
> - 文章模块方案：[docs/specs/article-module/spec.md](../../docs/specs/article-module/spec.md)

## 一、AI 能力完善（对应 agent TODO 的阶段任务）

### 阶段 1 · Token 计量

- [ ] `src/api/ai.ts`：`StreamAiChatOptions` 增 `onUsage` 回调，`parseSseBuffer` 分发 `usage` 帧；请求体透传新参数
- [ ] `src/views/ai/index.vue`：`ChatLine` 增 `usage`；消息气泡下方显示「本轮 x / 累计 y tokens」；会话抽屉显示累计

### 阶段 2 · 模型切换 + 推理程度

- [ ] `src/api/ai.ts`：请求体透传 `providerId/model/reasoningEffort`（当前 `streamAiChat` 只发 conversationId/message）
- [ ] `src/views/ai/index.vue`：输入区上方模型选择器（供应商+模型+推理程度），选择随请求发送；会话切换时回显上次选择

### 阶段 3 · RAG 进聊天

- [ ] `src/api/ai.ts`：`onSources` 回调 + `sources` 帧解析
- [ ] `src/views/ai/index.vue`：引用来源可折叠列表（标题 + 片段 + 相关度），点击跳知识库详情（H5 暂无知识库页 → 先只读展示，跳转延期登记）

## 二、文章模块（延期项）

- [ ] **评论点赞**：文章评论点赞/取消交互（依赖 server 评论点赞接口）
- [ ] **收藏**：文章收藏交互（依赖 server 收藏接口）
- [ ] **AI 草稿辅助**：如后续开放 H5 侧 AI 写作入口，对接 agent 草稿能力（当前优先 admin 编辑页）

## 已完成（归档参考）

- 文章模块 B3：文章流（置顶/分类）+ 详情（Markdown 渲染/点赞/评论楼中楼）、路由 `/articles`、`/articles/:id`
