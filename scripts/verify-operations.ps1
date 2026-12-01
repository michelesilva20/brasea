Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
. "$PSScriptRoot\infra-common.ps1"

$service = Join-Path (Get-BraseaRoot) 'services\operations-service'
Push-Location $service
try {
  & .\mvnw.cmd --version
  if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
  & .\mvnw.cmd -B verify
  exit $LASTEXITCODE
} finally {
  Pop-Location
}
