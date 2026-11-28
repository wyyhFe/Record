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

## 目录结构

```
apps/server/
├── src/main/java/com/record/
│   ├── modules/               # 业务模块（每个模块独立分包，结构统一）
│   │   ├── auth/              # 认证（手机号验证码 / GitHub OAuth / JWT 签发）
│   │   ├── user/              # 用户资料 / 账号绑定 / 登录设备
│   │   ├── diary/             # 日记（正文/媒体/点赞/评论）
│   │   ├── ledger/            # 账本（账本/流水/分类）
│   │   ├── calendar/          # 日历
│   │   ├── checkin/           # 打卡（任务/记录/奖牌）
│   │   ├── memorial/          # 纪念日
│   │   ├── location/          # 位置（定位/逆地理编码）
│   │   ├── reminder/          # 提醒
│   │   ├── recycle/           # 回收站
│   │   ├── tag/               # 标签（多模块通用）
│   │   ├── file/              # 文件上传
│   │   ├── dashboard/         # 首页仪表盘
│   │   ├── security/          # 账号安全
│   │   └── system/            # 系统配置/管理端支撑
│   ├── common/                # 横切层：aspect/cache/config/constant/context/enums/
│   │                          # exception/filter/interceptor/model/util
│   ├── integration/           # 外部集成：map（地图服务）、oauth（GitHub OAuth 参数化）
│   ├── internal/              # 内部接口：InternalLedgerController（agent 专用只读端点）
│   │                          # + InternalTokenInterceptor（INTERNAL_TOKEN 鉴权）
│   ├── scheduler/             # 定时任务
│   └── security/              # 认证拦截/账号上下文（AccountContext）
├── src/main/resources/
│   ├── application*.yaml      # 配置（dev 默认连本地覆盖变量；prod 用 env 注入）
│   └── db/migration/          # Flyway：V1__baseline.sql 唯一基线（禁止 V2+）
└── pom.xml
```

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

- **Flyway**：全量基线 `V1__baseline.sql` 唯一文件，改表直接改 V1（新库）+ 生产手工 DDL（见 docs/ops）；禁止新增 V2+。
- **主键**：MyBatis-Plus `@TableId` 默认 ASSIGN_ID 雪花；Python 侧对齐生成器在 agent（id_gen.py）。
- **internal 接口**：只给 agent 用，必须过 `InternalTokenInterceptor`；保持只读。
- **skip-worktree**：`application.yaml` 本地预填凭据，永不提交。
- **账号上下文**：用 `AccountContext`（`UserContext` 已 @Deprecated 薄壳委托它）。

## 细则

AI 编码代理工作方式见 [AGENTS.md](./AGENTS.md)；git 纪律见 [docs/CONVENTIONS.md](../docs/CONVENTIONS.md)。
