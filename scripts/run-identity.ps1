Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
. "$PSScriptRoot\infra-common.ps1"

Import-BraseaLocalEnv
if (-not $env:BRASEA_IDENTITY_MIGRATOR_PASSWORD -or -not $env:BRASEA_IDENTITY_APP_PASSWORD) {
  Write-Error "Senhas de migration ou runtime do identity ausentes em infra/compose/.env."
  exit 1
}

$env:SPRING_PROFILES_ACTIVE = 'local'
$env:BRASEA_IDENTITY_APP_USERNAME = 'identity_app'
$env:BRASEA_IDENTITY_APP_PASSWORD = $env:BRASEA_IDENTITY_APP_PASSWORD
$env:BRASEA_IDENTITY_MIGRATOR_USERNAME = 'identity_migrator'
$env:BRASEA_IDENTITY_MIGRATOR_PASSWORD = $env:BRASEA_IDENTITY_MIGRATOR_PASSWORD
$env:BRASEA_IDENTITY_JDBC_URL = 'jdbc:postgresql://127.0.0.1:5438/brasea_identity'

$service = Join-Path (Get-BraseaRoot) 'services\identity-service'
Push-Location $service
try {
  & .\mvnw.cmd spring-boot:run
  exit $LASTEXITCODE
} finally {
  Pop-Location
}
