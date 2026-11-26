# 本地开发 SSH 隧道：把远程服务器的 MySQL / Redis 映射到本机端口。
# 远程 3306/6379 未对公网开放（Navicat 需先 SSH 才能连），Spring Boot / agent 直连会被防火墙掐断，
# 所以本地起一条 SSH 隧道，JDBC / agent 改连本机映射口。
#
# 用法：保持本窗口开着别关，另开终端启动 Java / agent。
#   powershell -ExecutionPolicy Bypass -File .\dev-tunnel.ps1
#
# 映射关系（本机 -> 远程）：
#   127.0.0.1:13306 -> 123.207.210.150:3306  (MySQL，避开本机已占用的 3306)
#   127.0.0.1:16379 -> 123.207.210.150:6379  (Redis)

$SSH_KEY = "C:\Users\bgc-dev-f5\Desktop\1.pem"
$SSH_USER = "root"
$REMOTE_HOST = "123.207.210.150"

Write-Host "==> 开启 SSH 隧道：本机 13306->MySQL:3306, 16379->Redis:6379" -ForegroundColor Cyan
Write-Host "    保持本窗口开着；Ctrl+C 断开隧道。" -ForegroundColor Yellow

ssh -N `
  -L 13306:127.0.0.1:3306 `
  -L 16379:127.0.0.1:6379 `
  -i $SSH_KEY `
  -o StrictHostKeyChecking=no `
  -o ExitOnForwardFailure=yes `
  "$SSH_USER@$REMOTE_HOST"

Write-Host "==> 隧道已断开。" -ForegroundColor Red
