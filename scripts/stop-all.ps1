# 停止由 start-all.ps1 启动的全部 KnowAct 微服务
Get-CimInstance Win32_Process -Filter "Name='java.exe'" |
    Where-Object { $_.CommandLine -match 'ka-(auth|biz|ticket|knowledge|ai|eval|gateway).*\.jar' } |
    ForEach-Object {
        Stop-Process -Id $_.ProcessId -Force
        Write-Host "已停止 PID $($_.ProcessId)"
    }
