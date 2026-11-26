# Local dev SSH tunnel: forward remote MySQL / Redis to local ports.
# Remote 3306/6379 are NOT exposed to the public internet (Navicat needs SSH first),
# so Spring Boot / agent must connect through this tunnel.
#
# Keep this window OPEN. Start Java / agent in other windows.
#   powershell -ExecutionPolicy Bypass -File .\dev-tunnel.ps1
#
# Mapping (local -> remote):
#   127.0.0.1:13306 -> 123.207.210.150:3306  (MySQL, local 3306 is taken by MySQL80)
#   127.0.0.1:16379 -> 123.207.210.150:6379  (Redis)

$SSH_KEY = "C:\Users\bgc-dev-f5\Desktop\1.pem"
$SSH_USER = "root"
$REMOTE_HOST = "123.207.210.150"

Write-Host "==> SSH tunnel: local 13306 -> MySQL:3306, 16379 -> Redis:6379" -ForegroundColor Cyan
Write-Host "==> Keep this window open. Press Ctrl+C to disconnect." -ForegroundColor Yellow

ssh -N -L 13306:127.0.0.1:3306 -L 16379:127.0.0.1:6379 -i $SSH_KEY -o StrictHostKeyChecking=no -o ExitOnForwardFailure=yes "$SSH_USER@$REMOTE_HOST"

Write-Host "==> Tunnel disconnected." -ForegroundColor Red
