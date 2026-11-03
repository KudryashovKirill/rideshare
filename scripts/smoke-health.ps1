param([string]$GatewayUrl = 'http://localhost:8088')
$ErrorActionPreference = 'Stop'

$urls = @(
    # Health probes на основных портах
    "$GatewayUrl/livez", "$GatewayUrl/readyz",
    'http://localhost:8080/livez', 'http://localhost:8080/readyz',
    'http://localhost:8081/livez', 'http://localhost:8081/readyz',

    # Actuator Prometheus на служебных портах
    'http://localhost:9088/actuator/prometheus',
    'http://localhost:9080/actuator/prometheus',
    'http://localhost:9081/actuator/prometheus',

    # Инфраструктурные компоненты
    'http://localhost:9090/-/ready',   # Prometheus
    'http://localhost:9093/-/ready',   # Alertmanager
    'http://localhost:3100/ready',     # Loki
    'http://localhost:3200/ready',     # Tempo
    'http://localhost:3000/api/health' # Grafana
)

foreach ($url in $urls) {
    $response = Invoke-WebRequest -Uri $url -TimeoutSec 10 -SkipHttpErrorCheck
    if ($response.StatusCode -ne 200) { throw "Не готов ($($response.StatusCode)): $url" }
    [pscustomobject]@{ Url = $url; Status = [int]$response.StatusCode }
}