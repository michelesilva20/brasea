Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
. "$PSScriptRoot\infra-common.ps1"

$composeArgs = Get-BraseaComposeArguments
docker compose @composeArgs ps
exit $LASTEXITCODE
