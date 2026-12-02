Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
. "$PSScriptRoot\infra-common.ps1"

& "$PSScriptRoot\local-secrets.ps1" | Out-Null
Import-BraseaLocalEnv

foreach ($name in @(
    'BRASEA_KEYCLOAK_ADMIN_USERNAME',
    'BRASEA_KEYCLOAK_ADMIN_PASSWORD',
    'BRASEA_OPERATIONS_CLIENT_SECRET')) {
  $value = [Environment]::GetEnvironmentVariable($name)
  if ([string]::IsNullOrWhiteSpace($value)) {
    Write-Error "A variável $name está ausente em infra/compose/.env."
    exit 1
  }
}

function Hide-Secrets([string]$text) {
  if ([string]::IsNullOrEmpty($text)) { return '' }
  foreach ($name in @('BRASEA_KEYCLOAK_ADMIN_PASSWORD', 'BRASEA_OPERATIONS_CLIENT_SECRET', 'BRASEA_GATEWAY_CLIENT_SECRET')) {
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

$gatewayClients = Send-Keycloak -Method Get -Path '/admin/realms/brasea/clients?clientId=brasea-gateway'
$gatewayList = @($(if ([string]::IsNullOrWhiteSpace($gatewayClients) -or $gatewayClients -eq '[]') { @() } else { $gatewayClients | ConvertFrom-Json }))
if ($gatewayList.Count -eq 0) {
  throw 'Cliente brasea-gateway ausente. Execute scripts/provision-keycloak.ps1 antes deste script.'
}
$gatewayId = $gatewayList[0].id
$mappers = Send-Keycloak -Method Get -Path "/admin/realms/brasea/clients/$gatewayId/protocol-mappers/models"
$mapperList = @($(if ([string]::IsNullOrWhiteSpace($mappers) -or $mappers -eq '[]') { @() } else { $mappers | ConvertFrom-Json }))
$hasIdentity = $false
$hasOperations = $false
foreach ($mapper in $mapperList) {
  if ($mapper.name -eq 'audience-identity') { $hasIdentity = $true }
  if ($mapper.name -eq 'audience-operations') { $hasOperations = $true }
}
if (-not $hasIdentity) {
  throw 'Mapper audience-identity ausente no cliente brasea-gateway. Não alterei o cliente para evitar apagar a audiência do Identity.'
}
if (-not $hasOperations) {
  $mapperJson = (@{
    name = 'audience-operations'
    protocol = 'openid-connect'
    protocolMapper = 'oidc-audience-mapper'
    consentRequired = $false
    config = @{
      'included.custom.audience' = 'brasea-operations'
      'access.token.claim' = 'true'
      'id.token.claim' = 'false'
    }
  } | ConvertTo-Json -Depth 6 -Compress)
  Send-Keycloak -Method Post -Path "/admin/realms/brasea/clients/$gatewayId/protocol-mappers/models" -Json $mapperJson | Out-Null
  Write-Output 'Mapper audience-operations acrescentado ao brasea-gateway.'
} else {
  Write-Output 'Mapper audience-operations já existia no brasea-gateway.'
}

$scopeName = 'authorization.decide'
$scopes = Send-Keycloak -Method Get -Path "/admin/realms/brasea/client-scopes?q=$scopeName"
$scopeList = @($(if ([string]::IsNullOrWhiteSpace($scopes) -or $scopes -eq '[]') { @() } else { $scopes | ConvertFrom-Json }))
$scope = $scopeList | Where-Object { $_.name -eq $scopeName } | Select-Object -First 1
if ($null -eq $scope) {
  $scopeJson = (@{
    name = $scopeName
    description = 'Decisão de autorização empresarial entre serviços'
    protocol = 'openid-connect'
    attributes = @{
      'include.in.token.scope' = 'true'
      'display.on.consent.screen' = 'false'
    }
  } | ConvertTo-Json -Depth 5 -Compress)
  Send-Keycloak -Method Post -Path '/admin/realms/brasea/client-scopes' -Json $scopeJson | Out-Null
  $scopes = Send-Keycloak -Method Get -Path "/admin/realms/brasea/client-scopes?q=$scopeName"
  $scopeList = @($(if ([string]::IsNullOrWhiteSpace($scopes) -or $scopes -eq '[]') { @() } else { $scopes | ConvertFrom-Json }))
  $scope = $scopeList | Where-Object { $_.name -eq $scopeName } | Select-Object -First 1
  Write-Output 'Client scope authorization.decide criado.'
} else {
  Write-Output 'Client scope authorization.decide já existia.'
}
if ($null -eq $scope) {
  throw 'Não foi possível resolver o client scope authorization.decide.'
}

$opsClients = Send-Keycloak -Method Get -Path '/admin/realms/brasea/clients?clientId=brasea-operations'
$opsList = @($(if ([string]::IsNullOrWhiteSpace($opsClients) -or $opsClients -eq '[]') { @() } else { $opsClients | ConvertFrom-Json }))
$opsJson = (@{
  clientId = 'brasea-operations'
  name = 'BRASEA Operations'
  enabled = $true
  protocol = 'openid-connect'
  publicClient = $false
  secret = $env:BRASEA_OPERATIONS_CLIENT_SECRET
  standardFlowEnabled = $false
  implicitFlowEnabled = $false
  directAccessGrantsEnabled = $false
  serviceAccountsEnabled = $true
  frontchannelLogout = $false
  fullScopeAllowed = $false
  redirectUris = @()
  webOrigins = @()
  attributes = @{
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

if ($opsList.Count -eq 0) {
  Send-Keycloak -Method Post -Path '/admin/realms/brasea/clients' -Json $opsJson | Out-Null
  Write-Output 'Cliente brasea-operations criado.'
  $opsClients = Send-Keycloak -Method Get -Path '/admin/realms/brasea/clients?clientId=brasea-operations'
  $opsList = @($(if ([string]::IsNullOrWhiteSpace($opsClients) -or $opsClients -eq '[]') { @() } else { $opsClients | ConvertFrom-Json }))
} else {
  $opsId = $opsList[0].id
  $current = Send-Keycloak -Method Get -Path "/admin/realms/brasea/clients/$opsId" | ConvertFrom-Json
  $desired = $opsJson | ConvertFrom-Json
  $desired | Add-Member -NotePropertyName id -NotePropertyValue $opsId -Force
  if ($null -ne $current.protocolMappers) {
    $desired | Add-Member -NotePropertyName protocolMappers -NotePropertyValue $current.protocolMappers -Force
  }
  Send-Keycloak -Method Put -Path "/admin/realms/brasea/clients/$opsId" -Json ($desired | ConvertTo-Json -Depth 8 -Compress) | Out-Null
  Write-Output 'Cliente brasea-operations atualizado sem tocar usuários.'
}

$opsId = $opsList[0].id
$defaultScopes = Send-Keycloak -Method Get -Path "/admin/realms/brasea/clients/$opsId/default-client-scopes"
$defaultList = @($(if ([string]::IsNullOrWhiteSpace($defaultScopes) -or $defaultScopes -eq '[]') { @() } else { $defaultScopes | ConvertFrom-Json }))
$hasScope = $false
foreach ($item in $defaultList) {
  if ($item.name -eq $scopeName) { $hasScope = $true }
}
if (-not $hasScope) {
  Send-Keycloak -Method Put -Path "/admin/realms/brasea/clients/$opsId/default-client-scopes/$($scope.id)" -Json '' | Out-Null
  Write-Output 'Scope authorization.decide associado ao brasea-operations.'
} else {
  Write-Output 'Scope authorization.decide já estava associado ao brasea-operations.'
}

$opsMappers = Send-Keycloak -Method Get -Path "/admin/realms/brasea/clients/$opsId/protocol-mappers/models"
$opsMapperList = @($(if ([string]::IsNullOrWhiteSpace($opsMappers) -or $opsMappers -eq '[]') { @() } else { $opsMappers | ConvertFrom-Json }))
$hasOpsAudience = $false
foreach ($mapper in $opsMapperList) {
  if ($mapper.name -eq 'audience-identity') { $hasOpsAudience = $true }
}
if (-not $hasOpsAudience) {
  $mapperJson = (@{
    name = 'audience-identity'
    protocol = 'openid-connect'
    protocolMapper = 'oidc-audience-mapper'
    consentRequired = $false
    config = @{
      'included.custom.audience' = 'brasea-identity'
      'access.token.claim' = 'true'
      'id.token.claim' = 'false'
    }
  } | ConvertTo-Json -Depth 6 -Compress)
  Send-Keycloak -Method Post -Path "/admin/realms/brasea/clients/$opsId/protocol-mappers/models" -Json $mapperJson | Out-Null
  Write-Output 'Mapper audience-identity acrescentado ao brasea-operations.'
}

Write-Output 'Provisionamento de autenticação do Operations concluído. Nenhuma senha de usuário foi alterada.'
