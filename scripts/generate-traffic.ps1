param(
    [ValidateRange(1, 1000)][int]$Count = 30,
    [ValidateRange(0, 5000)][int]$IntervalMs = 200,
    [string]$ServiceUrl = 'http://localhost:8081',
    [string]$Issuer = 'http://localhost:8085/realms/rideshare'
)
$ErrorActionPreference = 'Stop'
if ($PSVersionTable.PSVersion.Major -lt 7) { throw 'Нужен PowerShell 7 (pwsh).' }

$token = & "$PSScriptRoot/get-service-token.ps1" -Issuer $Issuer
$statuses = @{}

for ($i = 0; $i -lt $Count; $i++) {
    $rideId = [guid]::NewGuid()
    $response = Invoke-WebRequest -Uri "$ServiceUrl/api/audit/rides/$rideId" `
        -Headers @{
            Authorization = "Bearer $token"
            'X-Request-ID' = [guid]::NewGuid().ToString()
        } -SkipHttpErrorCheck

    $status = [string][int]$response.StatusCode
    if ($status -notin @('200', '503')) {
        throw "Неожиданный HTTP $status; проверьте токен и настройки безопасности."
    }

    $statuses[$status] = 1 + [int]$statuses[$status]
    if ($IntervalMs -gt 0) { Start-Sleep -Milliseconds $IntervalMs }
}

[pscustomobject]@{
    Requests = $Count
    Statuses = ($statuses | ConvertTo-Json -Compress)
}