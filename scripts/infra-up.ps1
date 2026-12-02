Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
. "$PSScriptRoot\infra-common.ps1"

docker info --format '{{.ServerVersion}}' | Out-Null
if ($LASTEXITCODE -ne 0) {
  Write-Error "Docker Engine indisponível."
  exit 1
}

& "$PSScriptRoot\local-secrets.ps1"
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

$composeArgs = Get-BraseaComposeArguments
docker compose @composeArgs up -d --wait --wait-timeout 240
exit $LASTEXITCODE
