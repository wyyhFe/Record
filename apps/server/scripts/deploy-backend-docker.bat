@echo off
setlocal EnableDelayedExpansion

call :main %*
set "EXIT_CODE=%ERRORLEVEL%"
echo.
if not "%EXIT_CODE%"=="0" (
    echo ================================
    echo     FAILED [code: %EXIT_CODE%]
    echo ================================
)
if "%NO_PAUSE%"=="1" (
    endlocal ^& exit /b %EXIT_CODE%
)
echo Press any key to close...
pause >nul
endlocal ^& exit /b %EXIT_CODE%

:main
REM ============================================
REM  lifeRecord backend Docker deploy
REM  Flow: tar source -> scp -> remote in-container build (compose build+up)
REM  Backend Dockerfile is multi-stage: Maven runs inside Docker on the
REM  remote server, so no local JDK/Maven is required here.
REM  NOTE: the remote compose file at COMPOSE_DIR must define a service named
REM        "server" (image/container: liferecord-server). Rename it if it still
REM        uses the old "record-backend" names.
REM  Usage: deploy-backend-docker.bat [env]
REM ============================================

set "SERVER_IP=123.207.210.150"
set "SERVER_USER=root"
set "SSH_KEY=D:\1\life-record\lifeRecord-deploy\record.pem"

set "COMPOSE_DIR=/www/wwwroot/myproject"
set "IMAGE_NAME=liferecord-server"
set "IMAGE_TAG=latest"
set "CONTAINER_NAME=liferecord-server"
set "COMPOSE_SERVICE=server"

set "SSH_OPTS=-i "%SSH_KEY%" -o StrictHostKeyChecking=no -o UserKnownHostsFile=/dev/null -o LogLevel=ERROR"

set "ENV=%~1"
if "%ENV%"=="" set "ENV=prod"

set "SCRIPT_DIR=%~dp0"
REM monorepo 后本脚本位于 apps/server/scripts/，上一级即 apps/server（旧单仓布局曾指向 "..\record"，已废弃）
pushd "%SCRIPT_DIR%.." >nul
if errorlevel 1 (
    echo [ERROR] backend dir not found: %SCRIPT_DIR%..
    exit /b 1
)
if not exist "pom.xml" (
    echo [ERROR] pom.xml not found under %CD% - deploy script must stay at apps/server/scripts/
    popd >nul
    exit /b 1
)
if not exist "Dockerfile" (
    echo [ERROR] Dockerfile not found under %CD%
    popd >nul
    exit /b 1
)
set "PROJECT_DIR=%CD%"
popd >nul
set "TGZ=%TEMP%\apps-server-src.tgz"

echo ================================
echo     lifeRecord backend Docker deploy
echo ================================
echo env       : %ENV%
echo server    : %SERVER_USER%@%SERVER_IP%
echo image     : %IMAGE_NAME%:%IMAGE_TAG%
echo container : %CONTAINER_NAME%
echo compose   : %COMPOSE_DIR%
echo service   : %COMPOSE_SERVICE%
echo.

where ssh >nul 2>&1 || (echo [ERROR] ssh.exe not found & exit /b 1)
where scp >nul 2>&1 || (echo [ERROR] scp.exe not found & exit /b 1)
where tar >nul 2>&1 || (echo [ERROR] tar.exe not found & exit /b 1)
if not exist "%SSH_KEY%" (
    echo [ERROR] SSH key not found: %SSH_KEY%
    echo Please copy record.pem to that path or edit SSH_KEY in this script.
    exit /b 1
)

echo [1/6] pack source (skip target/recordJar/data/logs/.git)...
if exist "%TGZ%" del "%TGZ%" >nul 2>&1
pushd "%PROJECT_DIR%" >nul
tar -czf "%TGZ%" --exclude target --exclude recordJar --exclude data --exclude logs --exclude .git --exclude "*.log" .
set "TAR_RET=%ERRORLEVEL%"
popd >nul
if not "%TAR_RET%"=="0" (
    echo [FAIL] tar source failed
    exit /b 1
)
echo [OK] packed: %TGZ%
echo.

echo [2/6] prepare remote build dir...
ssh %SSH_OPTS% "%SERVER_USER%@%SERVER_IP%" "mkdir -p %COMPOSE_DIR% && rm -rf %COMPOSE_DIR%/recordJar && docker rm -f record-backend >/dev/null 2>&1; echo done"
if errorlevel 1 (
    echo [FAIL] remote mkdir failed
    exit /b 1
)
echo [OK]
echo.

echo [3/6] upload source and extract...
scp %SSH_OPTS% "%TGZ%" "%SERVER_USER%@%SERVER_IP%:%COMPOSE_DIR%/apps-server-src.tgz"
if errorlevel 1 ( echo [FAIL] source upload failed & exit /b 1 )
ssh %SSH_OPTS% "%SERVER_USER%@%SERVER_IP%" "cd %COMPOSE_DIR% && tar -xzf apps-server-src.tgz && rm -f apps-server-src.tgz"
if errorlevel 1 ( echo [FAIL] remote extract failed & exit /b 1 )
echo [OK] source ready in %COMPOSE_DIR%
echo.

echo [4/6] docker compose up --build...
ssh %SSH_OPTS% "%SERVER_USER%@%SERVER_IP%" "cd %COMPOSE_DIR% && (docker compose up -d --no-deps --build --force-recreate %COMPOSE_SERVICE% || docker-compose up -d --no-deps --build --force-recreate %COMPOSE_SERVICE%)"
if errorlevel 1 (
    echo [FAIL] compose up failed, check %COMPOSE_DIR%
    exit /b 1
)
echo [OK] image built + container recreated
echo.

echo [5/6] prune dangling images...
ssh %SSH_OPTS% "%SERVER_USER%@%SERVER_IP%" "docker image prune -f >/dev/null 2>&1; echo done"
echo.

echo Wait 10s for container start...
ping -n 11 127.0.0.1 >nul

echo [6/6] health check: http://127.0.0.1:8080/api/actuator/health
set /a HC_TRIES=0
:health_retry
set /a HC_TRIES+=1
if !HC_TRIES! GTR 6 (
    echo [FAIL] health check failed after 6 attempts - last 50 container log lines:
    ssh %SSH_OPTS% "%SERVER_USER%@%SERVER_IP%" "docker logs --tail 50 %CONTAINER_NAME% 2>&1"
    exit /b 1
)
REM 探活用服务器宿主机 curl（运行镜像装了 curl 也可容器内探活，宿主机方式两者通吃）；UP 匹配 {"status":"UP"}
ssh %SSH_OPTS% "%SERVER_USER%@%SERVER_IP%" "curl -sf -m 5 http://127.0.0.1:8080/api/actuator/health | grep -q UP"
if errorlevel 1 (
    echo [WAIT] attempt !HC_TRIES!/6 not ready yet, retry in 10s...
    ping -n 11 127.0.0.1 >nul
    goto health_retry
)
echo [OK] actuator health UP
echo.
echo [INFO] container status:
ssh %SSH_OPTS% "%SERVER_USER%@%SERVER_IP%" "docker ps --filter name=%CONTAINER_NAME% --format 'table {{.Names}}\t{{.Status}}\t{{.Ports}}'"
echo.
echo [INFO] last 20 log lines:
ssh %SSH_OPTS% "%SERVER_USER%@%SERVER_IP%" "docker logs --tail 20 %CONTAINER_NAME% 2>&1"
echo.

echo ================================
echo     backend deploy done
echo ================================
echo tail log: ssh -i "%SSH_KEY%" %SERVER_USER%@%SERVER_IP% "docker logs -f %CONTAINER_NAME%"
goto :eof
