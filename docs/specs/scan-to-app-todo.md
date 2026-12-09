---
title: 扫码 → 公开主页 → 唤起 App —— 执行任务
type: tasks
status: Draft
owner: web + b0-capacitor 两条线协同
created: 2026-12-09
updated: 2026-12-09
summary: 名片二维码已能扫出公开主页（H5，免登录）。App 上线后要补「已安装直接进 App、未安装留在网页」的深链闭环。本文档与 feat/b0-capacitor 分支对齐用。
scope: [web, android]
repos: [Record]
related: [agent-integration-plan.md]
---

# 执行任务：扫码 → H5 公开主页 → 唤起 App

## 背景（已完成，不在本 TODO 内）

名片页二维码已实现并验证可解码，扫码打开的是**免登录 H5 公开主页**：

| 已完成 | 位置 | 验证 |
| --- | --- | --- |
| 生成二维码（内容 = `${origin}/discover/user-profile/{id}`） | `apps/web/src/views/profile/card/index.vue` | 截图后用 jsQR 解码，得到正确 URL |
| 公开资料/公开日记接口匿名放行 | `apps/server/.../security/config/SecurityConfig.java`（`/users/public/**`、`/diaries/public/**`） | `./mvnw compile` 通过 |
| 公开主页路由免登录 | `apps/web/src/router/index.ts`（`meta.public: true`） | 无 token 访问页面可正常渲染；对照组 `/diary` 仍跳登录 |

**当前形态是完整的**：微信/系统相机扫码 → 看公开主页。App 没上线前，不需要做任何引导。

## 目标链路

```
扫码（系统相机 / 微信 / 浏览器）
  ├─ 装了 App（且在允许唤起的上下文）→ 直接进 App 的对方主页
  └─ 没装 / 微信内 / 唤起失败 → 留在 H5 公开主页（现状）
```

## 阶段 0 · 与 b0 分支对齐（闸门，先行）

先和 `feat/b0-capacitor` 确认以下事实，任一项没定就停在阶段 0：

- [ ] **包名**（applicationId），例如 `top.recordlife.app`
- [ ] **release 签名证书 SHA-256 指纹**（`keytool -list -v -keystore ...`），调试指纹不算数
- [ ] 壳是否已做**深链接住**：Capacitor 的 `appUrlOpen` 监听 + 冷启动初始 URL 处理
- [ ] 壳的 WebView 是否直接加载线上 `https://recordlife.top`（而不是打包进包里的本地 dist）
      —— 若加载本地 dist，深链要由壳自己解析并 `router.push`，行为不同
- [ ] 是否只做 Android（iOS 的 Universal Links 另立阶段）

**决策产出**：包名 + 指纹 + 深链方案（壳内路由 vs 系统 App Links）。

## 阶段 1 · 网站侧（web 分支做，与 b0 文件不重叠）

- [ ] 新增 `apps/web/public/.well-known/assetlinks.json`（占位包名/指纹，阶段 0 定稿后填）
      ```json
      [
        {
          "relation": ["delegate_permission/common.handle_all_urls"],
          "target": {
            "namespace": "android_app",
            "package_name": "<包名>",
            "sha256_cert_fingerprints": ["<release SHA-256>"]
          }
        }
      ]
      ```
- [ ] `apps/web/nginx.conf` 确保 `/.well-known/assetlinks.json` 可被直接访问
      （`try_files` 会兜住，但要确认不被 SPA fallback 成 index.html；建议显式 `location = /.well-known/assetlinks.json`）
- [ ] 公开主页加「打开 App」入口（仅移动 UA 显示，不挡内容）：
      - 已装 → 走 App Links（Android 会自动拉起；失败时给 `intent://` 兜底）
      - 未装 → 展示下载入口（Android 应用宝/官网 APK；微信内不跳 APK 直链）
- [ ] （可选，仅当"必须进 App"）微信内顶部提示「右上角 ⋯ → 在浏览器中打开」，`sessionStorage` 记住关闭
- [ ] 验证：手机系统相机扫码 → 已装直接进 App 主页；未装留在网页且显示下载入口

> 阶段完成时在此写一行总结（改了什么/验证结果）。

## 阶段 2 · Android 壳侧（b0-capacitor 分支做）

- [ ] `AndroidManifest.xml` 加 intent-filter：
      `android:autoVerify="true"`、`android:scheme="https"`、`android:host="recordlife.top"`、
      pathPrefix `/discover/user-profile/`
- [ ] Capacitor 侧接住深链：`appUrlOpen` 事件 + 冷启动 `getLaunchUrl()`，解析后路由到 `/discover/user-profile/:id`
- [ ] 确认 WebView 内路由能直达该页（现路由已支持）
- [ ] 验证：Android 12+ 真机，`adb shell am start -a android.intent.action.VIEW -d "https://recordlife.top/discover/user-profile/7"` 能直达该页

## 阶段 3 · 微信内策略（按需）

- [ ] 确认微信内是否必须进 App：
      - 只需看主页 → **不做**（现状即最优）
      - 必须进 App → 引导「在浏览器中打开」；如需一键拉起，评估微信开放标签 `wx-open-launch-app`（需认证公众号 + 开放平台绑定）
- [ ] 微信内禁止跳 APK 直链，Android 下载走应用宝或「浏览器中打开」

## 验证矩阵（阶段 1+2 完成后跑一遍）

| 场景 | 预期 |
| --- | --- |
| 系统相机扫，已装 App | 直接进 App 对方主页，无中间页 |
| 系统相机扫，未装 App | 打开 H5 公开主页，可见下载入口 |
| 微信扫码，任意状态 | 微信内打开 H5 公开主页，可正常浏览 |
| 浏览器打开链接，已装 App | Android 拉起 App；iOS Safari 可能不自动跳，依赖页内按钮 |
| Android 12+ 且验证失败 | 系统弹应用选择框 → 需重新核对签名指纹与 assetlinks |
| 无 token 访问公开主页 | 正常渲染，不跳登录 |

## 已知坑

1. **签名指纹必须是 release**；换签名/换密钥要同步更新 assetlinks，否则 Android 12+ 弹选择框。
2. **微信 WebView 不触发 App Links**，只有「在浏览器中打开」后才可能生效。
3. **iOS Safari 对 Universal Links 不自作主张**，不要指望微信→Safari 后自动跳 App，必须有页内按钮。
4. **Service Worker 缓存**：PWA 已启用（`registerType: 'autoUpdate'` + nginx `sw.js` no-cache）。调试深链时若行为与代码不符，先清站点数据，排除旧 SW 命中旧包。
5. **Capacitor 冷启动**：只监听 `appUrlOpen` 不够，必须处理 App 未运行时的初始 URL，否则冷启动落在首页。

## 回滚

- 阶段 1：移除公开主页的「打开 App」入口即可（assetlinks.json 留着无害）；`git revert` 对应提交。
- 阶段 2：回退 Manifest 的 intent-filter 后重新打包。
- 任何阶段出问题，H5 扫码看主页的现状不受影响。

## 明确不做

- **应用内扫码**（App 里打开相机扫别人名片）：另立需求；做好后扫到 URL 直接在 WebView 内 `router.push`，不需要 App Links。
- **小程序**：不在本链路范围。
