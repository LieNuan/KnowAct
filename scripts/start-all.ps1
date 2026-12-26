# 启动 KnowAct 全部微服务
# 前置条件：
#   1. 已按 .env.example 在项目根目录创建 .env（或已在系统中设置同名环境变量）
#   2. MySQL(默认 127.0.0.1:3306，库 knowact，已执行 sql/init.sql)、Redis(6379)、Nacos(8848) 已运行
#   3. 已执行 mvn -DskipTests package 完成构建
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'load-env.ps1')

$required = @('NACOS_USERNAME', 'NACOS_PASSWORD', 'KNOWACT_DB_PASSWORD', 'KNOWACT_REDIS_PASSWORD', 'KNOWACT_JWT_SECRET')
$missing = @($required | Where-Object {
        [string]::IsNullOrWhiteSpace([Environment]::GetEnvironmentVariable($_, 'Process'))
    })
if ($missing.Count -gt 0) {
    Write-Host ('缺少环境变量：' + ($missing -join ', ')) -ForegroundColor Red
    Write-Host '请先复制 .env.example 为 .env 并填写对应值（.env 已被 .gitignore 忽略），或直接设置系统环境变量。' -ForegroundColor Yellow
    exit 1
}
if ([string]::IsNullOrWhiteSpace($env:DEEPSEEK_API_KEY)) {
    Write-Host '提示：未检测到 DEEPSEEK_API_KEY，AI 问答将无法调用大模型（其它功能可用）' -ForegroundColor Yellow
}

$root = Split-Path -Parent $PSScriptRoot
$logDir = Join-Path $root 'logs'
New-Item -ItemType Directory -Force -Path $logDir | Out-Null
$services = @('ka-auth', 'ka-biz', 'ka-ticket', 'ka-knowledge', 'ka-ai', 'ka-eval', 'ka-gateway')
foreach ($s in $services) {
    $jar = Join-Path $root "$s\target\$s-1.0.0.jar"
    if (!(Test-Path $jar)) {
        Write-Host "缺少 $jar，请先在项目根目录执行：mvn -DskipTests package" -ForegroundColor Red
        exit 1
    }
    Start-Process -FilePath 'java' `
        -ArgumentList @('-Xmx384m', '-Dfile.encoding=UTF-8', "-Dnacos.logging.path=$logDir\nacos", '-jar', $jar) `
        -WorkingDirectory $root `
        -RedirectStandardOutput (Join-Path $logDir "$s.log") `
        -RedirectStandardError (Join-Path $logDir "$s.err") `
        -WindowStyle Hidden
    Write-Host "已启动 $s，日志：logs\$s.log"
    Start-Sleep -Seconds 2
}
Write-Host '全部微服务启动完成。网关 http://127.0.0.1:8080；前端 cd knowact-web; npm run dev 后访问 http://127.0.0.1:5173' -ForegroundColor Green
