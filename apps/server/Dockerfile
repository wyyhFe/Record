# lifeRecord 后端镜像（多阶段构建）
# 阶段一在容器内完成 Maven 编译——docker compose up --build 无需本地 JDK/Maven，
# 阶段二只携带运行时 JRE，镜像保持精简。
#
#   docker build -t liferecord-server .        （在 apps/server/ 目录下）
#   或在仓库根目录： docker compose up -d --build server

# ---------- 构建阶段 ----------
FROM maven:3.9-eclipse-temurin-21 AS build

WORKDIR /build

# 先拷 pom 单独跑依赖解析：源码变动时依赖层走缓存，增量构建更快
COPY pom.xml ./
# MAVEN_CENTRAL_MIRROR 可在构建时注入国内镜像（阿里云等），默认官方 Central。
# settings.xml 始终生成：有镜像走镜像，没有则是标准配置（mirrorOf 无法匹配任何仓库）。
ARG MAVEN_CENTRAL_MIRROR=
RUN mkdir -p /root/.m2 \
    && if [ -n "${MAVEN_CENTRAL_MIRROR}" ]; then \
         printf '<settings xmlns="http://maven.apache.org/SETTINGS/1.0.0"><mirrors><mirror><id>mirror</id><mirrorOf>central</mirrorOf><url>%s</url></mirror></mirrors></settings>' "${MAVEN_CENTRAL_MIRROR}" > /root/.m2/settings.xml; \
       else \
         printf '<settings xmlns="http://maven.apache.org/SETTINGS/1.0.0"/>' > /root/.m2/settings.xml; \
       fi \
    && mvn -B -ntp -s /root/.m2/settings.xml dependency:go-offline

COPY src ./src
RUN mvn -B -ntp -s /root/.m2/settings.xml package -DskipTests \
    && cp target/*.jar app.jar

# ---------- 运行阶段 ----------
FROM eclipse-temurin:21-jre

# 时区 + 字符集，日志和数据库时间一致
ENV TZ=Asia/Shanghai \
    LANG=C.UTF-8 \
    LC_ALL=C.UTF-8

WORKDIR /app

COPY --from=build /build/app.jar app.jar

# 日志目录（logback-spring.xml 的 ${LOG_PATH:-./logs} 从这里读）
# compose 已挂载 server-logs:/app/logs 持久化
ENV LOG_PATH=/app/logs

# 运行时 JVM 参数，部署时可通过 -e JAVA_OPTS=... 覆盖
ENV JAVA_OPTS="-Xms512m -Xmx1024m -Dfile.encoding=UTF-8 -Dsun.jnu.encoding=UTF-8 -XX:+UseG1GC -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=/app/logs"
ENV SPRING_PROFILES_ACTIVE=prod

# 健康检查依赖 curl（compose healthcheck / 容器内探活）
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/*

EXPOSE 8080

# exec 形式，让 java 接管 PID 1，正确处理 SIGTERM
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar --spring.profiles.active=$SPRING_PROFILES_ACTIVE"]
