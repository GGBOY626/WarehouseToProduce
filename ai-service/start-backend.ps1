$ErrorActionPreference = 'Stop'
if ((& java -version 2>&1 | Out-String) -notmatch 'version "21') {
    throw 'Java 21 is required. Set JAVA_HOME to a JDK 21 installation before starting the backend.'
}
# Load service configuration locally. Provider credentials remain in the Python process.
$aiEnvPath = Join-Path $PSScriptRoot '.env'
if (Test-Path -LiteralPath $aiEnvPath) {
    foreach ($line in [System.IO.File]::ReadAllLines($aiEnvPath)) {
        if ($line -match '^\s*([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.*?)\s*$') {
            $name = $Matches[1]
            $value = $Matches[2].Trim('"').Trim("'")
            if (-not [Environment]::GetEnvironmentVariable($name)) { [Environment]::SetEnvironmentVariable($name, $value, 'Process') }
        }
    }
}
if (-not $env:AI_INTERNAL_TOKEN -or $env:AI_INTERNAL_TOKEN.Length -lt 32) {
    Write-Warning 'AI is unavailable: set AI_INTERNAL_TOKEN (at least 32 random characters) in ai-service/.env. Starting ordinary warehouse services.'
}
if (-not $env:AI_SERVICE_URL) { $env:AI_SERVICE_URL = 'http://127.0.0.1:8000' }
$python = Join-Path $PSScriptRoot '.venv/Scripts/python.exe'
if (-not (Test-Path -LiteralPath $python)) { throw 'AI Python environment is missing. Follow ai-service/README.md first.' }
$root = Split-Path -Parent $PSScriptRoot
$aiProcess = Start-Process -FilePath $python -ArgumentList @('-m','uvicorn','app.main:app','--host','127.0.0.1','--port','8000','--no-access-log') -WorkingDirectory $PSScriptRoot -WindowStyle Hidden -PassThru
try {
    Push-Location (Join-Path $PSScriptRoot '../backend')
    & mvn spring-boot:run
    if ($LASTEXITCODE -ne 0) { throw 'Spring Boot startup failed.' }
}
finally {
    Pop-Location
    if ($aiProcess -and -not $aiProcess.HasExited) { Stop-Process -Id $aiProcess.Id -Force }
}
