# 初始化 Nacos 配置中心：创建 KnowAct 命名空间，清理旧项目配置，发布本项目公共配置
# 公共配置：namespace=knowact, group=DEFAULT_GROUP, dataId=knowact-common.yaml
# 说明：服务端 Nacos 2.1.0 较老，3.x 客户端在默认命名空间(public)下读取配置不兼容，因此统一使用自定义命名空间 knowact
# 使用 Nacos OpenAPI，修改会同步落库到 MySQL 的 nacos 库（tenant_info / config_info）
# 账号密码优先取参数，其次取环境变量 NACOS_USERNAME / NACOS_PASSWORD（支持根目录 .env，参考 .env.example）
param(
    [string]$Nacos = '',
    [string]$Username = '',
    [string]$Password = '',
    [string]$Namespace = 'knowact',
    [string]$NamespaceName = 'KnowAct 平台',
    [string]$Group = 'DEFAULT_GROUP'
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
. (Join-Path $PSScriptRoot 'load-env.ps1')

if ([string]::IsNullOrWhiteSpace($Username)) { $Username = $env:NACOS_USERNAME }
if ([string]::IsNullOrWhiteSpace($Password)) { $Password = $env:NACOS_PASSWORD }
if ([string]::IsNullOrWhiteSpace($Nacos)) {
    if (-not [string]::IsNullOrWhiteSpace($env:NACOS_SERVER_ADDR)) {
        $Nacos = 'http://' + $env:NACOS_SERVER_ADDR
    } else {
        $Nacos = 'http://127.0.0.1:8848'
    }
}
if ([string]::IsNullOrWhiteSpace($Username) -or [string]::IsNullOrWhiteSpace($Password)) {
    Write-Host '缺少 Nacos 账号：请设置环境变量 NACOS_USERNAME / NACOS_PASSWORD，或复制 .env.example 为 .env 并填写' -ForegroundColor Red
    exit 1
}

$configFile = Join-Path $root 'nacos\knowact-common.yaml'
if (!(Test-Path $configFile)) {
    Write-Host "缺少配置文件：$configFile" -ForegroundColor Red
    exit 1
}

# 1. 登录获取 accessToken
$login = Invoke-RestMethod -Uri "$Nacos/nacos/v1/auth/login" -Method Post `
    -Body @{ username = $Username; password = $Password } -ContentType 'application/x-www-form-urlencoded'
$token = $login.accessToken
if (!$token) {
    Write-Host 'Nacos 登录失败，请检查地址与账号密码' -ForegroundColor Red
    exit 1
}
Write-Host 'Nacos 登录成功' -ForegroundColor Green

# 2. 确保命名空间存在
$ns = Invoke-RestMethod -Uri "$Nacos/nacos/v1/console/namespaces?accessToken=$token"
$exists = @($ns.data | Where-Object { $_.namespace -eq $Namespace }).Count -gt 0
if (!$exists) {
    $created = Invoke-RestMethod -Uri "$Nacos/nacos/v1/console/namespaces?accessToken=$token" -Method Post -Body @{
        customNamespaceId = $Namespace
        namespaceName     = $NamespaceName
        namespaceDesc     = 'KnowAct AI 全栈平台公共配置命名空间'
    } -ContentType 'application/x-www-form-urlencoded'
    Write-Host "创建命名空间：$Namespace => $created" -ForegroundColor Green
} else {
    Write-Host "命名空间已存在：$Namespace"
}

# 3. 清理 public 默认命名空间中的旧项目配置（全部删除，本项目不再使用 public）
$pub = Invoke-RestMethod -Uri "$Nacos/nacos/v1/cs/configs?search=accurate&dataId=&group=&pageNo=1&pageSize=200&tenant=&accessToken=$token"
foreach ($item in @($pub.pageItems)) {
    $delUrl = "$Nacos/nacos/v1/cs/configs?dataId=$([uri]::EscapeDataString($item.dataId))&group=$([uri]::EscapeDataString($item.group))&tenant=&accessToken=$token"
    $ok = Invoke-RestMethod -Uri $delUrl -Method Delete
    Write-Host "删除 public 命名空间配置：$($item.dataId) [$($item.group)] => $ok"
}

# 4. 清理 knowact 命名空间中的旧配置（保留目标 dataId）
$targetDataId = 'knowact-common.yaml'
$cur = Invoke-RestMethod -Uri "$Nacos/nacos/v1/cs/configs?search=accurate&dataId=&group=&pageNo=1&pageSize=200&tenant=$Namespace&accessToken=$token"
foreach ($item in @($cur.pageItems)) {
    if ($item.dataId -eq $targetDataId) { continue }
    $delUrl = "$Nacos/nacos/v1/cs/configs?dataId=$([uri]::EscapeDataString($item.dataId))&group=$([uri]::EscapeDataString($item.group))&tenant=$Namespace&accessToken=$token"
    $ok = Invoke-RestMethod -Uri $delUrl -Method Delete
    Write-Host "删除旧配置：$($item.dataId) [$($item.group)] => $ok"
}

# 5. 发布 / 更新 KnowAct 公共配置
$content = Get-Content -Path $configFile -Raw -Encoding UTF8
$body = @{
    dataId  = $targetDataId
    group   = $Group
    tenant  = $Namespace
    content = $content
    type    = 'yaml'
}
$res = Invoke-RestMethod -Uri "$Nacos/nacos/v1/cs/configs?accessToken=$token" -Method Post `
    -Body $body -ContentType 'application/x-www-form-urlencoded; charset=utf-8'
Write-Host "发布配置：$targetDataId [$Group / $Namespace] => $res" -ForegroundColor Green

# 6. 输出当前配置
$after = Invoke-RestMethod -Uri "$Nacos/nacos/v1/cs/configs?search=accurate&dataId=&group=&pageNo=1&pageSize=200&tenant=$Namespace&accessToken=$token"
Write-Host "命名空间 $Namespace 当前配置总数：$($after.totalCount)"
$after.pageItems | ForEach-Object { Write-Host "  - $($_.dataId) [$($_.group)]" }
