Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
. "$PSScriptRoot\infra-common.ps1"

& "$PSScriptRoot\local-secrets.ps1" | Out-Null
Import-BraseaLocalEnv

foreach ($name in @(
    'BRASEA_KEYCLOAK_ADMIN_USERNAME',
    'BRASEA_KEYCLOAK_ADMIN_PASSWORD',
    'BRASEA_GATEWAY_CLIENT_SECRET',
    'BRASEA_DEV_USER_PASSWORD')) {
  $value = [Environment]::GetEnvironmentVariable($name)
  if ([string]::IsNullOrWhiteSpace($value)) {
    Write-Error "A variável $name está ausente em infra/compose/.env."
    exit 1
  }
}

function Hide-Secrets([string]$text) {
  if ([string]::IsNullOrEmpty($text)) { return '' }
  foreach ($name in @('BRASEA_KEYCLOAK_ADMIN_PASSWORD', 'BRASEA_GATEWAY_CLIENT_SECRET', 'BRASEA_DEV_USER_PASSWORD')) {
    $secret = [Environment]::GetEnvironmentVariable($name)
    if (-not [string]::IsNullOrEmpty($secret)) {
      $text = $text.Replace($secret, '[omisso]')
    }
  }
  if ($text.Length -gt 280) { return $text.Substring(0, 280) }
  return $text
}

function Send-Keycloak {
  param([string]$Method, [string]$Path, [string]$Json)
  $output = New-TemporaryFile
  $headersFile = New-TemporaryFile
  $arguments = @(
    '-sS', '-D', $headersFile.FullName, '-o', $output.FullName,
    '-X', $Method.ToUpperInvariant(),
    '-H', "Authorization: Bearer $script:AdminToken",
    '-H', 'Accept: application/json'
  )
  $bodyFile = $null
  if (-not [string]::IsNullOrEmpty($Json)) {
    $bodyFile = New-TemporaryFile
    [System.IO.File]::WriteAllText($bodyFile.FullName, $Json, [System.Text.UTF8Encoding]::new($false))
    $arguments += @('-H', 'Content-Type: application/json', '--data-binary', "@$($bodyFile.FullName)")
  }
  & curl.exe @arguments "http://127.0.0.1:8180$Path" 2>$null | Out-Null
  $statusLine = (Get-Content -LiteralPath $headersFile.FullName -TotalCount 1)
  $code = ($statusLine -replace 'HTTP/\S+\s+', '' -replace '\s.*', '').Trim()
  $text = [System.IO.File]::ReadAllText($output.FullName)
  Remove-Item -LiteralPath $output.FullName, $headersFile.FullName -Force
  if ($null -ne $bodyFile) { Remove-Item -LiteralPath $bodyFile.FullName -Force }
  if ($code -eq '404') { return $null }
  if ($code -notmatch '^2') {
    throw "Keycloak recusou $Method $Path com status $code. $(Hide-Secrets $text)"
  }
  return $text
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
$script:AdminToken = $tokenResponse.access_token
if ([string]::IsNullOrWhiteSpace($script:AdminToken)) {
  throw 'O Keycloak não devolveu um token administrativo.'
}

$realmPath = Join-Path (Get-BraseaRoot) 'infra\keycloak\realm\brasea-realm.json'
$realmJson = [System.IO.File]::ReadAllText($realmPath).Replace('${BRASEA_GATEWAY_CLIENT_SECRET}', $env:BRASEA_GATEWAY_CLIENT_SECRET)
$existing = Send-Keycloak -Method Get -Path '/admin/realms/brasea'
if ($null -eq $existing) {
  Send-Keycloak -Method Post -Path '/admin/realms' -Json $realmJson | Out-Null
  Write-Output 'Realm brasea criado.'
} else {
  $scriptFile = New-TemporaryFile
  $inputFile = New-TemporaryFile
  $outputFile = New-TemporaryFile
  [System.IO.File]::WriteAllText($scriptFile.FullName, @'
import json, sys
with open(sys.argv[1], encoding="utf-8-sig") as handle:
    realm = json.load(handle)
realm["displayName"] = "BRASEA"
realm["loginTheme"] = "brasea"
realm["registrationAllowed"] = False
realm["resetPasswordAllowed"] = True
realm["bruteForceProtected"] = True
realm["internationalizationEnabled"] = True
realm["supportedLocales"] = ["pt-BR"]
realm["defaultLocale"] = "pt-BR"
realm["sslRequired"] = "none"
realm["passwordPolicy"] = "length(12) and digits(1) and lowerCase(1) and upperCase(1) and specialChars(1) and notUsername(undefined)"
realm["smtpServer"] = {"host": "mailpit", "port": "1025", "from": "nao-responda@localhost", "fromDisplayName": "BRASEA", "ssl": "false", "starttls": "false", "auth": "false"}
with open(sys.argv[2], "w", encoding="utf-8") as handle:
    json.dump(realm, handle)
'@)
  [System.IO.File]::WriteAllText($inputFile.FullName, $existing, [System.Text.UTF8Encoding]::new($false))
  & python $scriptFile.FullName $inputFile.FullName $outputFile.FullName
  if ($LASTEXITCODE -ne 0) { throw 'Não foi possível preparar a atualização do realm.' }
  $updated = [System.IO.File]::ReadAllText($outputFile.FullName)
  Remove-Item $scriptFile.FullName, $inputFile.FullName, $outputFile.FullName -Force
  Send-Keycloak -Method Put -Path '/admin/realms/brasea' -Json $updated | Out-Null
  Write-Output 'Realm brasea atualizado sem apagar usuários.'
}

$clientJson = (@{
  clientId = 'brasea-gateway'
  name = 'BRASEA Gateway'
  enabled = $true
  protocol = 'openid-connect'
  publicClient = $false
  secret = $env:BRASEA_GATEWAY_CLIENT_SECRET
  standardFlowEnabled = $true
  implicitFlowEnabled = $false
  directAccessGrantsEnabled = $false
  serviceAccountsEnabled = $false
  frontchannelLogout = $true
  fullScopeAllowed = $true
  redirectUris = @('http://localhost:5173/login/oauth2/code/keycloak')
  webOrigins = @('http://localhost:5173')
  attributes = @{
    'pkce.code.challenge.method' = 'S256'
    'post.logout.redirect.uris' = 'http://localhost:5173/login'
    'oauth2.device.authorization.grant.enabled' = 'false'
  }
  protocolMappers = @(@{
    name = 'audience-identity'
    protocol = 'openid-connect'
    protocolMapper = 'oidc-audience-mapper'
    consentRequired = $false
    config = @{
      'included.custom.audience' = 'brasea-identity'
      'access.token.claim' = 'true'
      'id.token.claim' = 'false'
    }
  })
} | ConvertTo-Json -Depth 8 -Compress)

$clients = Send-Keycloak -Method Get -Path '/admin/realms/brasea/clients?clientId=brasea-gateway'
$clientList = @($(if ([string]::IsNullOrWhiteSpace($clients) -or $clients -eq '[]') { @() } else { $clients | ConvertFrom-Json }))
if ($clientList.Count -eq 0) {
  Send-Keycloak -Method Post -Path '/admin/realms/brasea/clients' -Json $clientJson | Out-Null
  Write-Output 'Cliente brasea-gateway criado.'
} else {
  $clientId = $clientList[0].id
  $desired = $clientJson | ConvertFrom-Json
  $desired | Add-Member -NotePropertyName id -NotePropertyValue $clientId -Force
  Send-Keycloak -Method Put -Path "/admin/realms/brasea/clients/$clientId" -Json ($desired | ConvertTo-Json -Depth 8 -Compress) | Out-Null
  Write-Output 'Cliente brasea-gateway atualizado.'
}

$userJson = (@{
  username = 'brasea.dev'
  email = 'brasea.dev@localhost'
  firstName = 'Usuário'
  lastName = 'de desenvolvimento'
  enabled = $true
  emailVerified = $true
  requiredActions = @()
  credentials = @(@{ type = 'password'; value = $env:BRASEA_DEV_USER_PASSWORD; temporary = $false })
} | ConvertTo-Json -Depth 6 -Compress)

$users = Send-Keycloak -Method Get -Path '/admin/realms/brasea/users?username=brasea.dev&exact=true'
$userList = @($(if ([string]::IsNullOrWhiteSpace($users) -or $users -eq '[]') { @() } else { $users | ConvertFrom-Json }))
if ($userList.Count -eq 0) {
  Send-Keycloak -Method Post -Path '/admin/realms/brasea/users' -Json $userJson | Out-Null
  Write-Output 'Usuário local de desenvolvimento criado.'
} else {
  $userId = $userList[0].id
  $passwordJson = (@{ type = 'password'; value = $env:BRASEA_DEV_USER_PASSWORD; temporary = $false } | ConvertTo-Json -Compress)
  Send-Keycloak -Method Put -Path "/admin/realms/brasea/users/$userId/reset-password" -Json $passwordJson | Out-Null
  Write-Output 'Usuário local de desenvolvimento já existia e foi reconciliado.'
}

$discovery = Invoke-RestMethod -Uri 'http://127.0.0.1:8180/realms/brasea/.well-known/openid-configuration'
if ($discovery.issuer -ne 'http://localhost:8180/realms/brasea') {
  throw "Issuer inesperado: $($discovery.issuer)"
}
if ($discovery.code_challenge_methods_supported -notcontains 'S256') {
  throw 'O realm não anunciou PKCE S256.'
}
Write-Output "Realm brasea disponível em $($discovery.issuer)."
