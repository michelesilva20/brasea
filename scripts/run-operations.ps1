Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
. "$PSScriptRoot\infra-common.ps1"

Import-BraseaLocalEnv
if (-not $env:BRASEA_OPERATIONS_MIGRATOR_PASSWORD -or -not $env:BRASEA_OPERATIONS_APP_PASSWORD) {
  Write-Error "Senhas de migration ou runtime do operations ausentes em infra/compose/.env."
  exit 1
}
if (-not $env:BRASEA_OPERATIONS_CLIENT_SECRET) {
  Write-Error "BRASEA_OPERATIONS_CLIENT_SECRET ausente. Execute scripts/provision-operations-auth.ps1."
  exit 1
}

$env:SPRING_PROFILES_ACTIVE = 'local'
$env:BRASEA_OPERATIONS_APP_USERNAME = 'operations_app'
$env:BRASEA_OPERATIONS_APP_PASSWORD = $env:BRASEA_OPERATIONS_APP_PASSWORD
$env:BRASEA_OPERATIONS_MIGRATOR_USERNAME = 'operations_migrator'
$env:BRASEA_OPERATIONS_MIGRATOR_PASSWORD = $env:BRASEA_OPERATIONS_MIGRATOR_PASSWORD
$env:BRASEA_OPERATIONS_JDBC_URL = 'jdbc:postgresql://127.0.0.1:5438/brasea_operations'
$env:BRASEA_OPERATIONS_CLIENT_SECRET = $env:BRASEA_OPERATIONS_CLIENT_SECRET

$service = Join-Path (Get-BraseaRoot) 'services\operations-service'
Push-Location $service
try {
  & .\mvnw.cmd spring-boot:run
  exit $LASTEXITCODE
} finally {
  Pop-Location
}
