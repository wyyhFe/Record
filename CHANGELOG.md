# Changelog

All notable changes to lifeRecord are documented in this file.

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
