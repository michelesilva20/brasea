Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
. "$PSScriptRoot\infra-common.ps1"
Import-BraseaLocalEnv

foreach ($name in @('BRASEA_KEYCLOAK_ADMIN_USERNAME', 'BRASEA_KEYCLOAK_ADMIN_PASSWORD')) {
  if ([string]::IsNullOrWhiteSpace([Environment]::GetEnvironmentVariable($name))) {
    Write-Error "A variável $name está ausente em infra/compose/.env."
    exit 1
  }
}

function New-RolePassword {
  $bytes = New-Object byte[] 18
  [System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
  $raw = ([Convert]::ToBase64String($bytes) -replace '[^A-Za-z0-9]', 'x')
  return "Aa1!$raw"
}

$accounts = @(
  @{ Username = 'brasea.gestor'; Email = 'brasea.gestor@localhost'; First = 'Gestor'; Last = 'de desenvolvimento'; Variable = 'BRASEA_MANAGER_USER_PASSWORD' },
  @{ Username = 'brasea.caixa'; Email = 'brasea.caixa@localhost'; First = 'Caixa'; Last = 'de desenvolvimento'; Variable = 'BRASEA_CASHIER_USER_PASSWORD' },
  @{ Username = 'brasea.kitchen'; Email = 'brasea.cozinha@localhost'; First = 'Cozinha'; Last = 'de desenvolvimento'; Variable = 'BRASEA_KITCHEN_USER_PASSWORD' }
)

$envFile = Join-Path (Get-BraseaRoot) 'infra\compose\.env'
foreach ($account in $accounts) {
  if ([string]::IsNullOrWhiteSpace([Environment]::GetEnvironmentVariable($account.Variable))) {
    $password = New-RolePassword
    Add-Content -LiteralPath $envFile -Encoding utf8 -Value "$($account.Variable)=$password"
    Set-Item -Path "Env:$($account.Variable)" -Value $password
  }
}

try {
  $tokenResponse = Invoke-RestMethod -Method Post -Uri 'http://127.0.0.1:8180/realms/master/protocol/openid-connect/token' -ContentType 'application/x-www-form-urlencoded' -Body @{
    client_id = 'admin-cli'
    grant_type = 'password'
    username = $env:BRASEA_KEYCLOAK_ADMIN_USERNAME
    password = $env:BRASEA_KEYCLOAK_ADMIN_PASSWORD
  }
} catch {
  throw 'Não foi possível autenticar o administrador local do Keycloak.'
}
$token = $tokenResponse.access_token
if ([string]::IsNullOrWhiteSpace($token)) { throw 'O Keycloak não devolveu um token administrativo.' }

foreach ($account in $accounts) {
  $listed = Invoke-RestMethod -Headers @{ Authorization = "Bearer $token" } -Uri "http://127.0.0.1:8180/admin/realms/brasea/users?username=$($account.Username)&exact=true"
  if ($listed.Count -gt 0) {
    Write-Output "$($account.Username) já existia e a senha não foi alterada."
    continue
  }
  $body = @{
    username = $account.Username
    email = $account.Email
    firstName = $account.First
    lastName = $account.Last
    enabled = $true
    emailVerified = $true
    requiredActions = @()
    credentials = @(@{ type = 'password'; value = [Environment]::GetEnvironmentVariable($account.Variable); temporary = $false })
  } | ConvertTo-Json -Depth 6 -Compress
  Invoke-RestMethod -Method Post -Headers @{ Authorization = "Bearer $token" } -ContentType 'application/json' -Uri 'http://127.0.0.1:8180/admin/realms/brasea/users' -Body $body | Out-Null
  Write-Output "$($account.Username) criado sem papel administrativo."
}
