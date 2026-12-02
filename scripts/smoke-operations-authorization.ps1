Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
. "$PSScriptRoot\infra-common.ps1"
Import-BraseaLocalEnv

foreach ($name in @(
    'BRASEA_DEV_USER_PASSWORD',
    'BRASEA_MANAGER_USER_PASSWORD',
    'BRASEA_CASHIER_USER_PASSWORD',
    'BRASEA_KITCHEN_USER_PASSWORD')) {
  if ([string]::IsNullOrWhiteSpace([Environment]::GetEnvironmentVariable($name))) {
    Write-Error "A variável $name está ausente em infra/compose/.env."
    exit 1
  }
}

$base = 'http://localhost:5173'
$organizationId = '0c17a22a-6d26-49cb-9d5b-847f26184ee8'
$unitCentro = '8db9dae9-6249-416e-a9c1-4945290f4b5a'
$unitNorte = '213fdb78-a37b-44e0-b343-fed7594ba070'
$foreignOrg = '4c87c555-cb29-4c23-a692-efb695bebca5'

function Invoke-Hop {
  param(
    [string]$Jar,
    [string]$Url,
    [string]$Method = 'GET',
    [string]$BodyFile,
    [string]$ContentType,
    [hashtable]$Headers = @{}
  )
  $headerFile = New-TemporaryFile
  $output = New-TemporaryFile
  $arguments = @('-sS', '-D', $headerFile.FullName, '-o', $output.FullName, '-c', $Jar, '-b', $Jar, '-X', $Method)
  foreach ($name in $Headers.Keys) { $arguments += @('-H', "${name}: $($Headers[$name])") }
  if ($BodyFile) {
    $arguments += @('--data-binary', "@$BodyFile")
    if ($ContentType) { $arguments += @('-H', "Content-Type: $ContentType") }
  }
  & curl.exe @arguments $Url | Out-Null
  $statusLine = (Get-Content -LiteralPath $headerFile.FullName -TotalCount 1)
  $location = ''
  foreach ($line in Get-Content -LiteralPath $headerFile.FullName) {
    if ($line -like 'Location:*') { $location = $line.Substring(9).Trim() }
  }
  $text = [System.IO.File]::ReadAllText($output.FullName)
  $code = ($statusLine -replace 'HTTP/\S+\s+', '' -replace '\s.*', '').Trim()
  Remove-Item $headerFile.FullName, $output.FullName -Force
  return [pscustomobject]@{ Status = [int]$code; Location = $location; Body = $text }
}

function Resolve-Next([string]$Current, [string]$Location) {
  if ($Location -match '^https?://') { return $Location }
  return ([Uri]::new([Uri]$Current, $Location)).AbsoluteUri
}

function Connect-Role([string]$Username, [string]$Password) {
  $jar = New-TemporaryFile
  $current = "$base/oauth2/authorization/keycloak"
  $hop = Invoke-Hop $jar.FullName $current
  if (-not $hop.Location) { throw "O gateway não iniciou o login de $Username." }
  $current = Resolve-Next $current $hop.Location
  $hop = Invoke-Hop $jar.FullName $current
  if ($hop.Body -notmatch 'action="([^"]+)"') { throw "Formulário Keycloak ausente para $Username." }
  $action = [System.Net.WebUtility]::HtmlDecode($Matches[1])
  if ($action -notmatch '^https?://') { $action = Resolve-Next $current $action }
  $form = New-TemporaryFile
  [System.IO.File]::WriteAllText(
    $form.FullName,
    'username=' + [uri]::EscapeDataString($Username) + '&password=' + [uri]::EscapeDataString($Password) + '&credentialId=')
  $hop = Invoke-Hop $jar.FullName $action 'POST' $form.FullName 'application/x-www-form-urlencoded'
  Remove-Item $form.FullName -Force
  $current = $action
  for ($i = 0; $i -lt 8 -and $hop.Location; $i++) {
    $current = Resolve-Next $current $hop.Location
    $hop = Invoke-Hop $jar.FullName $current
  }
  $csrf = ''
  foreach ($line in Get-Content $jar.FullName) {
    $parts = $line -split "`t"
    if ($parts.Length -ge 7 -and $parts[5] -eq 'XSRF-TOKEN') { $csrf = $parts[6] }
  }
  return @{ Jar = $jar.FullName; Csrf = $csrf }
}

function Invoke-Context([hashtable]$Session, [string]$Query, [int]$Expected) {
  $headers = @{
    Accept = 'application/json'
    'X-Correlation-Id' = "smoke-$(Get-Random)"
  }
  if ($Session.Csrf) { $headers['X-XSRF-TOKEN'] = $Session.Csrf }
  $hop = Invoke-Hop $Session.Jar "$base/api/v1/operations/context?$Query" 'GET' $null $null $headers
  if ($hop.Status -ne $Expected) {
    throw "Esperado $Expected e recebido $($hop.Status) para $Query."
  }
  if ($hop.Body -match 'eyJ|access_token|Bearer ') {
    throw 'A resposta expôs material de token.'
  }
  return $hop.Body
}

Write-Output 'Smoke Operations: autenticando papéis...'
$owner = Connect-Role 'brasea.dev' $env:BRASEA_DEV_USER_PASSWORD
$manager = Connect-Role 'brasea.gestor' $env:BRASEA_MANAGER_USER_PASSWORD
$cashier = Connect-Role 'brasea.caixa' $env:BRASEA_CASHIER_USER_PASSWORD
$kitchen = Connect-Role 'brasea.kitchen' $env:BRASEA_KITCHEN_USER_PASSWORD

$ownerBody = Invoke-Context $owner "organizationId=$organizationId" 200
if ($ownerBody -notmatch 'catalog.read') { throw 'OWNER sem catalog.read.' }

$managerBody = Invoke-Context $manager "organizationId=$organizationId&unitId=$unitCentro" 200
if ($managerBody -notmatch 'catalog.read') { throw 'MANAGER sem catalog.read na unidade atribuída.' }

Invoke-Context $manager "organizationId=$organizationId&unitId=$unitNorte" 403 | Out-Null
Invoke-Context $cashier "organizationId=$organizationId&unitId=$unitCentro" 403 | Out-Null
Invoke-Context $kitchen "organizationId=$organizationId&unitId=$unitNorte" 403 | Out-Null

$foreignHop = Invoke-Hop $owner.Jar "$base/api/v1/operations/context?organizationId=$foreignOrg" 'GET' $null $null @{
  Accept = 'application/json'
  'X-Correlation-Id' = "smoke-foreign-$(Get-Random)"
  'X-XSRF-TOKEN' = $owner.Csrf
}
if ($foreignHop.Status -notin 403, 404) {
  throw "Organização alheia deveria ser recusada e veio $($foreignHop.Status)."
}
$foreignStatus = $foreignHop.Status

Remove-Item -LiteralPath $owner.Jar, $manager.Jar, $cashier.Jar, $kitchen.Jar -Force -ErrorAction SilentlyContinue
Write-Output "Smoke Operations: quatro papéis validados. Organização alheia recusada com $foreignStatus."
exit 0
