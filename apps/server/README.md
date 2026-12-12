# apps/server — 业务后端

> Java 21 · Spring Boot 3.5 · MyBatis-Plus · MySQL · Redis · Flyway。业务后端 API（artifactId `record`，单模块）。

## 快速开始

```bash
./mvnw spring-boot:run          # Windows: mvnw.cmd；ctx-path=/api，端口 18080
./mvnw verify                   # 全量验证（单元测试无需数据库）
./mvnw compile                  # 仅编译，改完快速验证
```

健康检查：`http://localhost:18080/api/actuator/health`
容器内端口 8080，宿主映射 18080；compose 部署时 web/admin 的 nginx 会把 `/api` 反代过来。

## 本地配置（真实密钥不入库）

- `application-dev.yaml`：可提交的**开发模板**，默认 localhost、空密码。
- `application-local.yaml`：本机真实配置（数据库/Redis/OAuth/OSS Key、管理员手机号），已被 gitignore，**不会打包进 jar/镜像**。
- `application-local.example.yaml`：可提交的模板，clone 后复制为 `application-local.yaml` 再填。

```bash
cd apps/server
cp application-local.example.yaml application-local.yaml   # 首次
./mvnw spring-boot:run
```

`application.yaml` 通过 `spring.config.import` 以**外部文件**方式可选加载 `application-local.yaml`；
Docker/生产不加载它，仍走 `.env` / 环境变量。

## 目录结构

```
apps/server/
├── src/main/java/com/record/
│   ├── modules/               # 业务模块（每个模块独立分包，结构统一）
│   │   ├── auth/              # 认证（手机号+密码 / 用户名+密码 / GitHub·Google OAuth / JWT）
│   │   ├── user/              # 用户资料 / 第三方绑定 / 登录设备
│   │   ├── diary/             # 日记（正文/媒体/点赞/评论/公开流）
│   │   ├── calendar/          # 日历 / 那年今日
│   │   ├── checkin/           # 打卡（任务/记录/补卡/勋章）
│   │   ├── memorial/          # 纪念日
│   │   ├── location/          # 位置（定位/逆地理编码）
│   │   ├── weather/           # 天气
│   │   ├── reminder/          # 提醒计划 / 站内通知
│   │   ├── recycle/           # 回收站
│   │   ├── tag/               # 标签（日记模块）
│   │   ├── file/              # 文件上传
│   │   ├── dashboard/         # 仪表盘统计
│   │   ├── security/          # 内容安全
│   │   ├── admin/             # 管理台跨账号只读/管理接口
│   │   └── system/            # 菜单 / 用户 / 站点配置
│   ├── common/                # 横切层：aspect/cache/config/constant/context/enums/
│   │                          # exception/filter/interceptor/model/util
│   ├── integration/           # 外部集成：map（地图服务）、oauth（GitHub/Google OAuth）
│   ├── internal/              # 内部接口：InternalReportController（agent 专用只读端点）
│   │                          # + InternalTokenInterceptor（INTERNAL_TOKEN 鉴权）
│   ├── scheduler/             # 定时任务
│   └── security/              # 认证拦截/账号上下文（AccountContext）
├── src/main/resources/
│   ├── application*.yaml      # 配置（dev 默认连本地覆盖变量；prod 用 env 注入）
│   └── db/migration/          # Flyway：V1__baseline.sql 唯一基线（禁止 V2+）
└── pom.xml
```

## 主要接口分组

| 前缀                                                 | 内容                                                     |
| ---------------------------------------------------- | -------------------------------------------------------- |
| `/auth/**`                                           | 注册/登录/刷新/登出、OAuth、找回密码、身份绑定、登录设备 |
| `/users/**`                                          | 当前用户资料、头像更新                                   |
| `/diaries/**`                                        | 日记 CRUD、公开流/公开详情、点赞、评论                   |
| `/checkin/**`                                        | 打卡任务/记录/热力图/日明细/补卡/勋章                    |
| `/memorials/**`                                      | 纪念日 CRUD                                              |
| `/calendar/**` · `/memories/on-this-day`             | 日历摘要 / 那年今日                                      |
| `/reminders/**` · `/notifications/**`                | 提醒设置、站内通知、SSE 推送                             |
| `/tags/**` · `/tag-templates/**` · `/recycle-bin/**` | 标签 / 标签模板 / 回收站                                 |
| `/admin/**`                                          | 管理台跨账号只读/管理接口                                |
| `/internal/**`                                       | agent 专用只读接口（`X-Internal-Token`）                 |

## 模块内分层约定（以 diary 为例）

```
diary/
├── controller/    # DiaryController / DiaryInteractController（REST 端点）
├── service/       # DiaryService 接口 + impl/DiaryServiceImpl 实现
├── mapper/        # MyBatis-Plus BaseMapper 接口
└── model/
    ├── dto/       # 入参（CreateDiaryRequest…）
    ├── entity/    # 表实体（@TableId ASSIGN_ID 雪花）
    └── vo/        # 出参（DiaryVO…）
```

新模块照此四层 + model 三包结构复制。

## 约定与红线

- **Flyway**：全量基线 `V1__baseline.sql` 唯一文件，改表直接改 V1（新库）；存量库按需手工执行 DDL（不进仓库版本库）。禁止新增 V2+。
- **主键**：MyBatis-Plus `@TableId` 默认 ASSIGN_ID 雪花；Python 侧对齐生成器在 agent（id_gen.py）。
- **internal 接口**：只给 agent 用，必须过 `InternalTokenInterceptor`；保持只读。
- **skip-worktree**：`application.yaml` 本地预填凭据，永不提交。
- **账号上下文**：用 `AccountContext`（`UserContext` 已 @Deprecated 薄壳委托它）。

## 细则

AI 编码代理工作方式见 [AGENTS.md](./AGENTS.md)；git 纪律见 [docs/CONVENTIONS.md](../../docs/CONVENTIONS.md)。
