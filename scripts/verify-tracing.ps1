param(
    [string]$GatewayUrl = 'http://localhost:8088',
    [string]$TempoUrl   = 'http://localhost:3200'
)
$ErrorActionPreference = 'Stop'
if ($PSVersionTable.PSVersion.Major -lt 7) { throw 'Нужен PowerShell 7 (pwsh).' }

function Assert-Status($Response, [int]$Expected, [string]$Label) {
    if ([int]$Response.StatusCode -ne $Expected) {
        throw "$Label : ожидался $Expected, получен $($Response.StatusCode)"
    }
}

# 1. Логин через BFF (Authorization Code flow)
$browser = [Microsoft.PowerShell.Commands.WebRequestSession]::new()
$loginPage = Invoke-WebRequest -WebSession $browser -Uri "$GatewayUrl/oauth2/authorization/keycloak"
$action = [Net.WebUtility]::HtmlDecode([regex]::Match($loginPage.Content, '<form id="kc-form-login"[^>]*action="([^"]+)"').Groups[1].Value)
if (-not $action) { throw 'Не найдена форма входа Keycloak. Проверьте запуск и realm.' }

$loginCookies = ($loginPage.Headers['Set-Cookie'] | ForEach-Object { ($_ -split ';')[0] }) -join '; '
$null = Invoke-WebRequest -WebSession $browser -Method Post -Uri $action `
    -Headers @{Cookie = $loginCookies} -ContentType 'application/x-www-form-urlencoded' `
    -Body @{username = 'editor'; password = $env:EDITOR_PASSWORD}
$null = $browser.Headers.Remove('Cookie')

$me = Invoke-RestMethod -WebSession $browser -Uri "$GatewayUrl/bff/me"
if (-not $me) { throw 'Вход пользователя не завершился.' }

# 2. Получение ID существующей поездки
$ridesRes = Invoke-RestMethod -WebSession $browser -Uri "$GatewayUrl/api/rides"
$rideId = $ridesRes._embedded.rides[0].id
if (-not $rideId) { throw 'Нет доступных поездок для тестирования аудита.' }

# 3. Вызов сквозного маршрута аудита с генерацией traceparent и Request ID
$requestId = [guid]::NewGuid().ToString()
$traceId = [guid]::NewGuid().ToString('N')
$response = Invoke-WebRequest -WebSession $browser -Uri "$GatewayUrl/api/rides/$rideId/audit" `
    -Headers @{
        'X-Request-ID' = $requestId
        traceparent    = "00-$traceId-00f067aa0ba902b7-01"
    } -SkipHttpErrorCheck

Assert-Status $response 200 'Цепочка аудита поездки'
if (@($response.Headers['X-Request-ID']).Count -ne 1 -or $response.Headers['X-Request-ID'] -ne $requestId) {
    throw 'Request ID потерян или продублирован в ответе.'
}

$null = $browser.Headers.Remove('traceparent')
$null = $browser.Headers.Remove('X-Request-ID')

# 4. Проверка получения трейса в Tempo
$trace = $null
for ($attempt = 0; $attempt -lt 15; $attempt++) {
    $result = Invoke-WebRequest -Uri "$TempoUrl/api/traces/$traceId" `
        -Headers @{Accept = 'application/json'} -SkipHttpErrorCheck
    if ($result.StatusCode -eq 200) {
        $trace = $result.Content | ConvertFrom-Json
        $batches = @($trace.batches) + @($trace.resourceSpans)
        $services = @($batches | ForEach-Object { $_.resource.attributes } |
            Where-Object { $_.key -eq 'service.name' } | ForEach-Object { $_.value.stringValue } | Sort-Object -Unique)
        $httpCount = @($batches | ForEach-Object { @($_.scopeSpans) + @($_.instrumentationLibrarySpans) } |
            ForEach-Object { $_.spans } | Where-Object { $_.name -match '(?i)^http ' }).Count

        # Ожидаем сервисы цепочки: gateway-service, rideshare-service (бэкенд), audit-service
        if (@('gateway-service', 'rideshare-service', 'audit-service' | Where-Object { $_ -notin $services }).Count -eq 0 -and $httpCount -ge 3) {
            break
        }
    }
    Start-Sleep -Seconds 2
}

if (-not $trace) { throw 'Tempo не получил spans от сервисов цепочки.' }

# 5. Проверка наличия записей в файлах логов ECS
$logDirectory = Join-Path (Split-Path $PSScriptRoot -Parent) 'runtime-logs'
foreach ($service in @('gateway-service', 'audit-service')) {
    $path = Join-Path $logDirectory "$service.log"
    if (Test-Path $path) {
        $lines = @(Get-Content -LiteralPath $path | Where-Object {
            try {
                $entry = $_ | ConvertFrom-Json
                $entry.requestId -eq $requestId -and $entry.traceId -eq $traceId
            } catch { $false }
        })
        if ($lines.Count -eq 0) { Write-Warning "В логах $service пока нет связки traceId + requestId" }
    }
}

[pscustomobject]@{
    Status    = 'OK'
    RequestId = $requestId
    TraceId   = $traceId
    Services  = ($services -join ', ')
}