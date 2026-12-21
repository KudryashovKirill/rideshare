param(
    [string]$GatewayUrl = 'http://localhost:8088',
    [switch]$SkipFaultExperiment
)
$ErrorActionPreference = 'Stop'
if ($PSVersionTable.PSVersion.Major -lt 7) { throw 'Нужен PowerShell 7 (pwsh).' }

function Query-Prom([string]$Query) {
    $response = Invoke-RestMethod ('http://localhost:9090/api/v1/query?query=' + [uri]::EscapeDataString($Query))
    if ($response.status -ne 'success') { throw "Ошибка PromQL: $Query" }
    @($response.data.result)
}

function Is-Firing {
    $alerts = (Invoke-RestMethod http://localhost:9090/api/v1/alerts).data.alerts
    @($alerts | Where-Object { $_.labels.alertname -eq 'RideshareAuditHighErrorRatio' -and $_.state -eq 'firing' }).Count -gt 0
}

# 1. Smoke test
Write-Host '1. Проверка доступности endpoints...' -ForegroundColor Cyan
$null = & "$PSScriptRoot/smoke-health.ps1" -GatewayUrl $GatewayUrl

# 2. Проверка targets в Prometheus
Write-Host '2. Проверка targets в Prometheus...' -ForegroundColor Cyan
$targets = @((Invoke-RestMethod http://localhost:9090/api/v1/targets).data.activeTargets)
if ($targets.Count -ne 3 -or @($targets | Where-Object { $_.health -ne 'up' }).Count) {
    throw "В Prometheus должны быть ровно три target в UP. Сейчас найдено: $($targets.Count)"
}

# 3. Сброс режима и генерация базового трафика
$null = & "$PSScriptRoot/set-diagnostic-mode.ps1" -Mode NORMAL
$null = & "$PSScriptRoot/generate-traffic.ps1" -Count 15 -IntervalMs 100

# 4. Проверка источников в Grafana
Write-Host '3. Проверка источников данных Grafana...' -ForegroundColor Cyan
$auth = 'Basic ' + [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes("admin:$env:GRAFANA_PASSWORD"))
$sources = @(Invoke-RestMethod -Headers @{Authorization = $auth} http://localhost:3000/api/datasources)
foreach ($uid in @('prometheus', 'loki', 'tempo')) {
    if ($uid -notin $sources.uid) { throw "В Grafana нет datasource $uid." }
}

# 5. Проверка поступления логов в Loki
Write-Host '4. Проверка сбора логов через Alloy в Loki...' -ForegroundColor Cyan
$logsReady = $false
for ($i = 0; $i -lt 12; $i++) {
    $logQuery = '{job="rideshare-apps"} | json | outcome="success"'
    $logs = Invoke-RestMethod ('http://localhost:3100/loki/api/v1/query_range?limit=10&query=' + [uri]::EscapeDataString($logQuery))
    if (@($logs.data.result).Count -gt 0) {
        $logsReady = $true
        break
    }
    Start-Sleep -Seconds 2
}
if (-not $logsReady) { Write-Warning 'Loki еще не накопил структурированные логи или Alloy находится в процессе синхронизации.' }

# 6. Проверка прикладных метрик в Prometheus
Write-Host '5. Проверка метрик audit-service...' -ForegroundColor Cyan
foreach ($query in @(
    'http_server_requests_seconds_bucket{job="audit-service",uri="/api/audit/rides/{id}",le="0.5"}',
    'audit_requests_total{result="success"}',
    'audit_processing_seconds_count{result="success"}',
    'audit_active'
)) {
    if (@(Query-Prom $query).Count -eq 0) { throw "Нет метрики в Prometheus: $query" }
}

# 7. Эксперимент со сбоем (Fault Injection)
$faultResult = 'SKIPPED'
if (-not $SkipFaultExperiment) {
    Write-Host '6. Запуск контролируемого эксперимента со сбоем (FAIL 503)...' -ForegroundColor Yellow
    try {
        $null = & "$PSScriptRoot/set-diagnostic-mode.ps1" -Mode FAIL -Seconds 120
        $firing = $false
        for ($i = 0; $i -lt 14; $i++) {
            $null = & "$PSScriptRoot/generate-traffic.ps1" -Count 12 -IntervalMs 100
            Start-Sleep -Seconds 3
            if (Is-Firing) { $firing = $true; break }
        }
        if (-not $firing) { throw 'Правило RideshareAuditHighErrorRatio не перешло в firing при доле 503.' }
        Write-Host '-> Алерт успешно перешел в FIRING' -ForegroundColor Red

        # Проверка доставки в Alertmanager
        $delivered = $false
        for ($i = 0; $i -lt 8; $i++) {
            $received = @(Invoke-RestMethod http://localhost:9093/api/v2/alerts)
            if (@($received | Where-Object { $_.labels.alertname -eq 'RideshareAuditHighErrorRatio' }).Count) {
                $delivered = $true; break
            }
            Start-Sleep -Seconds 2
        }
        if (-not $delivered) { throw 'Alertmanager не получил firing alert.' }
        Write-Host '-> Алерт успешно доставлен в Alertmanager' -ForegroundColor Green
    } finally {
        $null = & "$PSScriptRoot/set-diagnostic-mode.ps1" -Mode NORMAL
    }

    # Ожидание восстановления (resolved)
    Write-Host '7. Ожидание восстановления и снятия алерта...' -ForegroundColor Cyan
    $recovered = $false
    for ($i = 0; $i -lt 18; $i++) {
        $null = & "$PSScriptRoot/generate-traffic.ps1" -Count 5 -IntervalMs 100
        Start-Sleep -Seconds 4
        if (-not (Is-Firing)) { $recovered = $true; break }
    }
    if (-not $recovered) { throw 'Alert не погас после NORMAL и выхода ошибок из скользящего окна.' }
    Write-Host '-> Алерт погас (RESOLVED)' -ForegroundColor Green
    $faultResult = '503 -> firing -> Alertmanager -> NORMAL -> resolved'
}

[pscustomobject]@{
    Status          = 'OK'
    Targets         = $targets.Count
    FaultExperiment = $faultResult
}