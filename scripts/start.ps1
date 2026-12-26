param(
  [string]$ProjectDir = (Split-Path -Parent $PSScriptRoot)
)
$ErrorActionPreference = 'Stop'
Set-Location $ProjectDir
if (-not (Test-Path '.env')) {
  throw 'Missing .env. Copy .env.example to .env and set strong passwords first.'
}
docker compose up -d --build
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
Write-Host 'Warehouse stack started. Grafana: http://localhost:3000  Prometheus: http://localhost:9090'
