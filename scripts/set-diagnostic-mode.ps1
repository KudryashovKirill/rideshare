param(
    [ValidateSet('NORMAL', 'SLOW', 'FAIL')][string]$Mode = 'NORMAL',
    [ValidateRange(1, 120)][int]$Seconds = 90,
    [string]$ServiceUrl = 'http://localhost:8081'
)
$ErrorActionPreference = 'Stop'

# Эндпоинт открыт в SecurityConfig через permitAll()
$response = Invoke-RestMethod -Method Post `
    -Uri "$ServiceUrl/api/audit/diagnostic/mode?mode=$Mode&seconds=$Seconds"

Write-Output $response