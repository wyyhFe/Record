# Changelog

All notable changes to lifeRecord are documented in this file.

# [v2.0.2](https://github.com/wyyhFe/Record/compare/v2.0.1...v2.0.2) (2026-12-13)

## 🐛 Bug Fixes
- [`db13b82`](https://github.com/wyyhFe/Record/commit/db13b82)  fix(web): usePaging 用 as Ref&lt;T[]&gt; 收窄泛型，兼容 Vue 3.5 深度解包

# [v2.0.1](https://github.com/wyyhFe/Record/compare/v2.0.0...v2.0.1) (2026-12-13)

# [v2.0.0](https://github.com/wyyhFe/Record/compare/v1.4.0...v2.0.0) (2026-12-13)

## ✨ New Features
- [`4966895`](https://github.com/wyyhFe/Record/commit/4966895)  feat(admin): 后台 UI 全局升级——暖色动态主题 + 磨砂玻璃 + dashboard 图表 
- [`bee2cbb`](https://github.com/wyyhFe/Record/commit/bee2cbb)  feat(admin): 侧栏图标接入 lucide、页签图标、光束终点与加深渐变 
- [`13df72e`](https://github.com/wyyhFe/Record/commit/13df72e)  feat(admin): 双形态壳层、暖色主题与账号设置 
- [`8193a6c`](https://github.com/wyyhFe/Record/commit/8193a6c)  feat(server): 文章/评论通用模块与日记互动表迁移 
- [`16be1af`](https://github.com/wyyhFe/Record/commit/16be1af)  feat(admin): 文章列表、Markdown 编辑页与分类管理 
- [`992f189`](https://github.com/wyyhFe/Record/commit/992f189)  feat(web): H5 文章流与详情页 

## 🐛 Bug Fixes
- [`8d3084a`](https://github.com/wyyhFe/Record/commit/8d3084a)  fix(admin): 首页页签指向仪表盘、侧栏高亮与深色 hover、时间线重写 
- [`01f0ef5`](https://github.com/wyyhFe/Record/commit/01f0ef5)  fix(agent): 修复 LangGraph 1.x 下的 mypy strict 报错与两个失效单测 

## 🔒 Security Issues
- [`8b59fbf`](https://github.com/wyyhFe/Record/commit/8b59fbf)  chore(server): 本地配置收敛到 application-local 覆盖层 

## 💥 Breaking Changes
- [`b603567`](https://github.com/wyyhFe/Record/commit/b603567)  refactor!: 彻底移除记账(ledger)功能 
- [`acc1524`](https://github.com/wyyhFe/Record/commit/acc1524)  refactor(server): 账号权限重构与个人记录边界收敛 
- [`c59dc6a`](https://github.com/wyyhFe/Record/commit/c59dc6a)  refactor(web): 去社区化、访客公开流与设置整合

# [v1.3.0](https://github.com/wyyhFe/Record/compare/v1.2.0...v1.3.0) (2026-12-07)

## ✨ New Features
- [`ce35b64`](https://github.com/wyyhFe/Record/commit/ce35b64)  feat(agent): LangGraph 聊天图骨架接入（Batch 1） 
- [`904555a`](https://github.com/wyyhFe/Record/commit/904555a)  feat(agent): Batch2 LangGraph 工具层 + 只读查账工具 + tool SSE 帧契约实现 
- [`737bf1e`](https://github.com/wyyhFe/Record/commit/737bf1e)  feat(ai): B3 前端确认卡组件 + 解析型工具接入注册表 
- [`4d90ff2`](https://github.com/wyyhFe/Record/commit/4d90ff2)  feat(ai): 聊天正文/推理面板 markdown 渲染 —— 加粗斜体列表不再裸吐符号 
- [`ed2cf98`](https://github.com/wyyhFe/Record/commit/ed2cf98)  feat(ai): 解析型工具确认卡打通 —— ai_card SSE 帧下发意图/草稿，前端挂确认卡走 REST 落库 
- [`2257340`](https://github.com/wyyhFe/Record/commit/2257340)  feat(ai): 确认卡改弹窗交互+历史持久化；日记详情页 markdown 富文本回显 
- [`4e61b03`](https://github.com/wyyhFe/Record/commit/4e61b03)  feat(ai): 确认卡弹窗化+一键写入；输入栏改版；日记正文润色与预览 
- [`1701914`](https://github.com/wyyhFe/Record/commit/1701914)  feat(yaml):放开docker中Mysql与Redis端口开启外网访问移除本机ssh脚本连接 

## 🐛 Bug Fixes
- [`c2ecec5`](https://github.com/wyyhFe/Record/commit/c2ecec5)  fix(ai): 图路径补传 reasoning_content —— 思考过程面板恢复 
- [`a99c91f`](https://github.com/wyyhFe/Record/commit/a99c91f)  fix(auth): OAuth 回调地址补 context-path，失败按意图回跳前端 
- [`a913851`](https://github.com/wyyhFe/Record/commit/a913851)  fix(oauth): GitHub token/user 端点参数化 —— 支持 CF Worker 反代切换 

## 🔒 Security Issues
- [`a3817cc`](https://github.com/wyyhFe/Record/commit/a3817cc)  fix: 生产/开发配置移除硬编码数据库密码，改为环境变量注入

# [v1.2.0](https://github.com/wyyhFe/Record/compare/v1.1.1...v1.2.0) (2026-11-27)

## ✨ New Features
- [`07f6eae`](https://github.com/wyyhFe/Record/commit/07f6eae)  feat: AI reasoning 持久化/标签 AI 建议/写日记页与详情页重构等批次改动 
- [`afb0814`](https://github.com/wyyhFe/Record/commit/afb0814)  feat(diary): 详情页点赞状态/互动重构 + 导航滚动分割 
- [`9e0f694`](https://github.com/wyyhFe/Record/commit/9e0f694)  feat(tags): 推荐标签自动生成/换一批 + 记账标签收支类型 + AI 输入发送贴边 

## 🐛 Bug Fixes
- [`67adc6c`](https://github.com/wyyhFe/Record/commit/67adc6c)  fix(docker): compose 必填校验文案改英文 + 新增分支验证制纪律 
- [`998db7d`](https://github.com/wyyhFe/Record/commit/998db7d)  fix(docker): 容器连接信息统一 env 取值 + 占位注释 + 纪律补充

# [v1.1.1](https://github.com/wyyhFe/Record/compare/v1.1.0...v1.1.1) (2026-11-27)

## 🐛 Bug Fixes
- [`19ec2a2`](https://github.com/wyyhFe/Record/commit/19ec2a2)  fix(docker): v1.1.0 后的部署修复合集 — 镜像源注入/Maven settings/server 端口/agent venv shebang/Redis 环境变量/CI 修复

# [v1.1.0](https://github.com/wyyhFe/Record/compare/v1.0.1...v1.1.0) (2026-11-26)

## ✨ New Features
- [`b9c3c19`](https://github.com/wyyhFe/Record/commit/b9c3c19)  feat(agent): 新增 AI 域服务骨架（域分割第一步） 
- [`b68cf4c`](https://github.com/wyyhFe/Record/commit/b68cf4c)  feat(agent): 会话/聊天/润写 SSE 能力（域分割第二步） 
- [`6bc1d54`](https://github.com/wyyhFe/Record/commit/6bc1d54)  feat(knowledge): 新增知识库 + RAG 检索（域分割第三步） 
- [`ae19629`](https://github.com/wyyhFe/Record/commit/ae19629)  feat(provider): 新增供应商管理 CRUD + 连通性测试（域分割第四步） 
- [`fa553e4`](https://github.com/wyyhFe/Record/commit/fa553e4)  feat!: 删除 Java AI/知识库模块，域移交 Python 并补齐账单分析（域分割第五步） 
- [`809bdca`](https://github.com/wyyhFe/Record/commit/809bdca)  feat(web): 前端 AI/知识库接口切换到 /agent 域（域分割第七步） 
- [`8880d5c`](https://github.com/wyyhFe/Record/commit/8880d5c)  feat!: AI 域整体迁移至 Python agent（域分割 feat/python-agent 合入 main） 
- [`deab326`](https://github.com/wyyhFe/Record/commit/deab326)  feat(ai): AI 助手会话/账单分析/模型设置全面完善 

## 🐛 Bug Fixes
- [`dce2937`](https://github.com/wyyhFe/Record/commit/dce2937)  fix(agent): 401/403 统一返回 ApiResponse 信封（对齐 Java，前端 code 解析） 
- [`7b21473`](https://github.com/wyyhFe/Record/commit/7b21473)  fix(agent): SSE 端点异常全兜底转 event:error 帧，杜绝逃逸成 JSON

# [v1.0.1](https://github.com/wyyhFe/Record/compare/v1.0.0...v1.0.1) (2026-11-25)

# v1.0.0 (2026-11-25)

## ✨ New Features
- [`375bfb4`](https://github.com/wyyhFe/Record/commit/375bfb4)  feat: init lifeRecord monorepo 
- [`1d11aca`](https://github.com/wyyhFe/Record/commit/1d11aca)  feat(auth): OAuth 回调按客户端分流（WEB/ADMIN）——admin 登录闭环 

## 🐛 Bug Fixes
- [`24c60c8`](https://github.com/wyyhFe/Record/commit/24c60c8)  fix(ci): server aop 显式版本对齐父 POM + CI 模型诊断 + Dependabot 固定升级窗口 
- [`298dfeb`](https://github.com/wyyhFe/Record/commit/298dfeb)  fix(admin): Admin CI typecheck 42 个 TS 错误修复 + 清理存量 lint 债 
- [`72e9f07`](https://github.com/wyyhFe/Record/commit/72e9f07)  fix(docker): compose JDBC URL characterEncoding utf8mb4→UTF-8（Connector/J 不认 MySQL 字符集名，握手即抛 UnsupportedEncodingException） 
- [`c9a26ea`](https://github.com/wyyhFe/Record/commit/c9a26ea)  fix(server): CORS 白名单支持生产域名——CORS_ALLOWED_ORIGIN_PATTERNS 环境变量注入 + compose 透传 OAuth 回调变量
