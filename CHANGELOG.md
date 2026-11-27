# Changelog

All notable changes to lifeRecord are documented in this file.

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
