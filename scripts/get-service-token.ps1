param(
    [string]$Issuer = 'http://localhost:8085/realms/rideshare',
    [string]$ClientId = 'rideshare-service-client',
    [string]$ClientSecret = $env:SERVICE_CLIENT_SECRET
)
$ErrorActionPreference = 'Stop'

$response = Invoke-RestMethod -Method Post -Uri "$Issuer/protocol/openid-connect/token" `
    -ContentType 'application/x-www-form-urlencoded' -Body @{
        grant_type    = 'client_credentials'
        client_id     = $ClientId
        client_secret = $ClientSecret
    }

$response.access_token
