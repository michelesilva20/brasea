Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
. "$PSScriptRoot\infra-common.ps1"

$root = Get-BraseaRoot
foreach ($service in @('identity-service', 'gateway')) {
  Push-Location (Join-Path $root "services\$service")
  try {
    & .\mvnw.cmd -B verify
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
  } finally {
    Pop-Location
  }
}
