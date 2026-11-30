Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
. "$PSScriptRoot\infra-common.ps1"

$envFile = Join-Path (Get-BraseaRoot) 'infra\compose\.env'
if (Test-Path -LiteralPath $envFile) {
  Write-Output "Credenciais locais já existem em infra/compose/.env. O arquivo não foi recriado."
  exit 0
}

function New-LocalSecret {
  $bytes = New-Object byte[] 32
  $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
  try {
    $rng.GetBytes($bytes)
  } finally {
    $rng.Dispose()
  }
  return -join ($bytes | ForEach-Object { $_.ToString('x2') })
}

$names = @(
  'BRASEA_BOOTSTRAP_PASSWORD',
  'BRASEA_IDENTITY_MIGRATOR_PASSWORD',
  'BRASEA_IDENTITY_APP_PASSWORD',
  'BRASEA_OPERATIONS_MIGRATOR_PASSWORD',
  'BRASEA_OPERATIONS_APP_PASSWORD',
  'BRASEA_PRODUCTION_MIGRATOR_PASSWORD',
  'BRASEA_PRODUCTION_APP_PASSWORD',
  'BRASEA_ANALYTICS_MIGRATOR_PASSWORD',
  'BRASEA_ANALYTICS_APP_PASSWORD',
  'BRASEA_BLOOM_MIGRATOR_PASSWORD',
  'BRASEA_BLOOM_APP_PASSWORD',
  'BRASEA_KEYCLOAK_DB_PASSWORD',
  'BRASEA_KEYCLOAK_ADMIN_PASSWORD'
)

$lines = New-Object System.Collections.Generic.List[string]
$lines.Add('# Gerado localmente para desenvolvimento. Não versionar.')
$lines.Add('BRASEA_KEYCLOAK_ADMIN_USERNAME=brasea-local')
foreach ($name in $names) {
  $lines.Add("$name=$(New-LocalSecret)")
}

$utf8 = New-Object System.Text.UTF8Encoding $false
[System.IO.File]::WriteAllLines($envFile, $lines, $utf8)
Write-Output "Credenciais locais gravadas em infra/compose/.env. Valores não exibidos."
