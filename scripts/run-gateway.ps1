Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
. "$PSScriptRoot\infra-common.ps1"

Import-BraseaLocalEnv
if (-not $env:BRASEA_GATEWAY_CLIENT_SECRET) {
  Write-Error "Segredo do cliente do gateway ausente em infra/compose/.env."
  exit 1
}

$env:SPRING_PROFILES_ACTIVE = 'local'
$service = Join-Path (Get-BraseaRoot) 'services\gateway'
Push-Location $service
try {
  & .\mvnw.cmd spring-boot:run
  exit $LASTEXITCODE
} finally {
  Pop-Location
}
