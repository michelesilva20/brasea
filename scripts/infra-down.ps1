Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
. "$PSScriptRoot\infra-common.ps1"

$composeArgs = Get-BraseaComposeArguments
docker compose @composeArgs down
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
Write-Output "Infraestrutura local encerrada. Volumes nomeados foram preservados."
