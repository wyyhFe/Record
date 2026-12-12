# apps/server/AGENTS.md — Java 业务后端（AI 代理细则）

> 通用规则、红线、命令速查在根 [AGENTS.md](../../AGENTS.md)；本文件只放 server 特有的内容。

## 改代码前

- 分层结构固定：`controller → service/impl → mapper → model/{dto,entity,vo}`，新模块照 diary 模块复制。
- 实体主键 `@TableId`（ASSIGN_ID 雪花）；表变更走 Flyway `V1__baseline.sql`（唯一基线，直接改它）+ 生产手工 DDL，**生产库严禁 DROP**。
- 出参一律 VO，入参一律 DTO；VO 加字段前先想前端是否需要（如 DiaryVO.liked 由 buildVO 按 viewerId 计算）。
- 账号上下文用 `AccountContext`；`UserContext` 已 @Deprecated。
- 删除评论类权限判断示例：`isCommentAuthor || isDiaryOwner` 双许可模式（见 DiaryServiceImpl.deleteComment）。

## internal 接口（给 agent 用）

- 位置 `com/record/internal/`：`InternalReportController`（日记/打卡/纪念日只读）+ `InternalTokenInterceptor`（`INTERNAL_TOKEN` 头校验）。
- 新增 internal 端点：保持只读、参数化 env、过同一拦截器；agent 侧对应封装在 `apps/agent/app/ai/report_client.py`。

## OAuth（GitHub）

- `integration/oauth/`：`GithubOAuthProvider` 全参数化（tokenUrl/userUrl 来自 config，默认官方，走 CF Worker 反代时由 env 覆盖 `GITHUB_TOKEN_URL/GITHUB_USER_URL`）。
- 回调链路 env：`GITHUB_CLIENT_ID/SECRET/REDIRECT_URI` + `OAUTH_FRONTEND_CALLBACK_URL`。
- Ov23li 前缀 = GitHub App（回调 URI 前缀匹配）；Iv1 = OAuth App（全等）。

## 验证

```bash
./mvnw compile        # 快速验证
./mvnw verify         # CI 同款（单测无需 DB）
```

本地配置：`application-dev.yaml` 是可提交的开发模板；真实地址/密码/OAuth/OSS Key 放 `apps/server/application-local.yaml`（gitignore，外部文件加载，不进 jar）。首次 `cp application-local.example.yaml application-local.yaml` 再填；`mvn -Dlocal` 会丢 datasource，别用。
