# Admin 端待办（apps/admin：管理台 + C 端）

> 方案与背景：
>
> - 产品方向与信息架构：[docs/specs/product-direction.md](../../docs/specs/product-direction.md)
> - AI 能力完善方案：[docs/specs/ai-enhancement/spec.md](../../docs/specs/ai-enhancement/spec.md)
> - 文章模块方案：[docs/specs/article-module/spec.md](../../docs/specs/article-module/spec.md)

## 一、Admin C 端补齐（P0）

- [ ] **标签管理**：当前账号的标签列表、系统模板、新建/删除；位置 `views/user-center/tags`，接口复用 `api/tags.ts`
- [ ] **我的勋章**：勋章墙（全部/已获得/未获得 + 收集进度）；接口补 `/checkin/medals` 封装
- [ ] **打卡记录**：按日期查看当日明细；复用 `getCheckinDayTimeline` 封装
- [ ] **补卡**：本月剩余次数 + 补卡入口；补 `/checkin/records/mend`、`/checkin/mend-remaining`
- [ ] **那年今日**：不建独立页，在 admin C 端首页 `/me/home` 加一块

> 新增 C 端页面需要同步 `sys_menu` 的 `layout=user` 菜单行：新库改 `V1__baseline.sql`，存量库另出幂等 SQL。

## 二、Admin C 端体验对齐（P1）

- [ ] **日记互动**：详情页补点赞、评论列表/发表/删除、分享；列表补点赞/评论数
- [ ] **生活周报**：列表、生成、详情；agent 接口已存在
- [ ] **日记列表筛选**：公开/私有可见范围筛选
- [ ] **首页**：天气/每日短句、勋章快捷入口、跨模块最近记录（按需）

## 三、AI 能力完善（admin 部分）

- [ ] **阶段 1 · Token 计量**：`src/views/business/ai-provider/index.vue` 的 models 编辑表格补 `contextWindow` / `maxTokens` 两列
- [ ] **阶段 2 · 模型切换**：models 编辑补 `supportsReasoning` 勾选（可选，缺省不传）
- [ ] **阶段 5 · 登记项**：admin 用量统计页（按用户/场景/模型聚合 token 与耗时）；成本估算（模型单价配置）

## 四、文章模块（延期项）

- [ ] **AI 草稿辅助**：admin 编辑页内嵌 AI 面板，对接 apps/agent 新场景；正文分析（字数/阅读时长）由 AI 或前端算，不入库（关联 agent、web TODO）
- [ ] **文章回收站**：admin 软删复用回收站（当前直接软删；关联 server TODO）
- [ ] **评论管理页**：本期未建（菜单已撤），评论在各内容详情维护；如需统一管理台再立 `views/business/comment/index.vue`

## 五、可选（P2）

- [ ] **AI 会话管理**：新建/切换/重命名/删除抽屉，思考过程，工具调用卡片
- [ ] **管理台勋章规则 / 评论审核**：需要新增 server `/admin/**` 接口，单独立项（关联 server TODO）
- [ ] **标签模板 CRUD**：运营标签库目前只能查看模板并添加到账号

## 已完成（归档参考）

- 文章模块 B2：文章列表 + Markdown 编辑页 + 分类管理（菜单经 `docs/ops/article-module.sql` 补种）
