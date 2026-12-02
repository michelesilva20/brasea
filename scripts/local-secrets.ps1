Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
. "$PSScriptRoot\infra-common.ps1"

$envFile = Join-Path (Get-BraseaRoot) 'infra\compose\.env'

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

function New-DevPassword {
  return 'A' + (New-LocalSecret).Substring(0, 12) + 'a1!'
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
  'BRASEA_KEYCLOAK_ADMIN_PASSWORD',
  'BRASEA_GATEWAY_CLIENT_SECRET',
  'BRASEA_OPERATIONS_CLIENT_SECRET'
)

if (Test-Path -LiteralPath $envFile) {
  $present = @{}
  foreach ($line in Get-Content -LiteralPath $envFile) {
    if ($line -match '^\s*([A-Z0-9_]+)=') { $present[$Matches[1]] = $true }
  }
  $added = New-Object System.Collections.Generic.List[string]
  foreach ($name in @('BRASEA_GATEWAY_CLIENT_SECRET', 'BRASEA_OPERATIONS_CLIENT_SECRET')) {
    if (-not $present.ContainsKey($name)) { $added.Add("$name=$(New-LocalSecret)") }
  }
  if (-not $present.ContainsKey('BRASEA_DEV_USER_PASSWORD')) {
    $added.Add("BRASEA_DEV_USER_PASSWORD=$(New-DevPassword)")
  }
  if ($added.Count -eq 0) {
    Write-Output "Credenciais locais já existem em infra/compose/.env. O arquivo não foi recriado."
    exit 0
  }
  $utf8 = New-Object System.Text.UTF8Encoding $false
  [System.IO.File]::AppendAllLines($envFile, $added, $utf8)
  Write-Output "Chaves locais ausentes foram acrescentadas em infra/compose/.env. Valores não exibidos."
  exit 0
}

$lines = New-Object System.Collections.Generic.List[string]
$lines.Add('# Gerado localmente para desenvolvimento. Não versionar.')
$lines.Add('BRASEA_KEYCLOAK_ADMIN_USERNAME=brasea-local')
foreach ($name in $names) {
  $lines.Add("$name=$(New-LocalSecret)")
}
$lines.Add("BRASEA_DEV_USER_PASSWORD=$(New-DevPassword)")

$utf8 = New-Object System.Text.UTF8Encoding $false
[System.IO.File]::WriteAllLines($envFile, $lines, $utf8)
Write-Output "Credenciais locais gravadas em infra/compose/.env. Valores não exibidos."
