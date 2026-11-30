Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
. "$PSScriptRoot\infra-common.ps1"
Import-BraseaLocalEnv
if ([string]::IsNullOrWhiteSpace($env:BRASEA_DEV_USER_PASSWORD)) {
  throw 'Senha do usuário de desenvolvimento ausente.'
}

$jar = New-TemporaryFile

function Invoke-Hop {
  param([string]$Url, [string]$Method = 'GET', [string]$BodyFile, [string]$ContentType, [hashtable]$Headers = @{})
  $headerFile = New-TemporaryFile
  $output = New-TemporaryFile
  $arguments = @('-sS', '-D', $headerFile.FullName, '-o', $output.FullName, '-c', $jar.FullName, '-b', $jar.FullName, '-X', $Method)
  foreach ($name in $Headers.Keys) { $arguments += @('-H', "${name}: $($Headers[$name])") }
  if ($BodyFile) {
    $arguments += @('--data-binary', "@$BodyFile")
    if ($ContentType) { $arguments += @('-H', "Content-Type: $ContentType") }
  }
  & curl.exe @arguments $Url | Out-Null
  $statusLine = (Get-Content -LiteralPath $headerFile.FullName -TotalCount 1)
  $location = ''
  $etag = ''
  foreach ($line in Get-Content -LiteralPath $headerFile.FullName) {
    if ($line -like 'Location:*') { $location = $line.Substring(9).Trim() }
    if ($line -like 'ETag:*') { $etag = $line.Substring(5).Trim() }
  }
  $text = [System.IO.File]::ReadAllText($output.FullName)
  Remove-Item $headerFile.FullName, $output.FullName -Force
  return [pscustomobject]@{ Status = $statusLine; Location = $location; Body = $text; ETag = $etag }
}

function Resolve-Next([string]$Current, [string]$Location) {
  if ($Location -match '^https?://') { return $Location }
  $base = [Uri]$Current
  return ([Uri]::new($base, $Location)).AbsoluteUri
}

function Connect-BraseaDev {
  $current = 'http://localhost:5173/oauth2/authorization/keycloak'
  $hop = Invoke-Hop $current
  if ($hop.Location -eq '') { throw 'O gateway não iniciou o redirecionamento.' }
  $current = Resolve-Next $current $hop.Location
  $hop = Invoke-Hop $current
  if ($hop.Body -notmatch 'action="([^"]+)"') { throw 'Formulário de acesso do Keycloak não encontrado.' }
  $action = [System.Net.WebUtility]::HtmlDecode($Matches[1])
  if ($action -notmatch '^https?://') { $action = Resolve-Next $current $action }
  if ($action -notmatch '^http://localhost:8180/') { throw 'O formulário não aponta para o Keycloak local.' }
  $form = New-TemporaryFile
  [System.IO.File]::WriteAllText($form.FullName, 'username=brasea.dev&password=' + [uri]::EscapeDataString($env:BRASEA_DEV_USER_PASSWORD) + '&credentialId=')
  $current = $action
  $hop = Invoke-Hop $current 'POST' $form.FullName 'application/x-www-form-urlencoded'
  Remove-Item $form.FullName -Force
  for ($i = 0; $i -lt 6 -and $hop.Location; $i++) {
    $current = Resolve-Next $current $hop.Location
    $hop = Invoke-Hop $current
  }
}

function Get-Csrf {
  foreach ($line in Get-Content $jar.FullName) {
    $parts = $line -split "`t"
    if ($parts.Length -ge 7 -and $parts[5] -eq 'XSRF-TOKEN') { return $parts[6] }
  }
  throw 'Cookie CSRF ausente.'
}

function Read-Field([string]$Json, [string]$Name) {
  if ($Json -match ('"' + $Name + '":"([^"]+)"')) { return $Matches[1] }
  if ($Json -match ('"' + $Name + '":(\d+)')) { return $Matches[1] }
  throw "Campo $Name ausente."
}

Connect-BraseaDev
$created = Invoke-Hop 'http://localhost:5173/api/v1/identity/profiles/me' 'PUT' $null $null @{ 'X-XSRF-TOKEN' = (Get-Csrf); Accept = 'application/json' }
if ($created.Status -notmatch ' 201 ' -and $created.Status -notmatch ' 200 ') { throw 'O provisionamento não concluiu.' }
if ($created.Body -match 'eyJ|access_token') { throw 'A resposta de perfil expôs um token.' }
$id = Read-Field $created.Body 'id'
$etag = $created.ETag
if ([string]::IsNullOrWhiteSpace($etag)) { throw 'ETag ausente.' }
Write-Output "perfil provisionado id=$id status=$($created.Status.Trim())"

$body = New-TemporaryFile
[System.IO.File]::WriteAllText($body.FullName, '{"displayName":"Usuário da plataforma"}')
$patched = Invoke-Hop 'http://localhost:5173/api/v1/identity/profiles/me' 'PATCH' $body.FullName 'application/json' @{ 'X-XSRF-TOKEN' = (Get-Csrf); 'If-Match' = $etag; Accept = 'application/json' }
Remove-Item $body.FullName -Force
if ($patched.Status -notmatch ' 200 ') { throw 'A atualização do nome não concluiu.' }
if ((Read-Field $patched.Body 'displayName') -ne 'Usuário da plataforma') { throw 'O nome persistido não voltou na resposta.' }
if ((Read-Field $patched.Body 'id') -ne $id) { throw 'A atualização trocou o identificador.' }
Write-Output 'perfil atualizado sem trocar o id'

$logoutHeaders = New-TemporaryFile
& curl.exe -sS -D $logoutHeaders.FullName -o NUL -c $jar.FullName -b $jar.FullName -X POST -H "X-XSRF-TOKEN: $(Get-Csrf)" 'http://localhost:5173/api/v1/auth/logout' | Out-Null
$logout = Get-Content $logoutHeaders.FullName -TotalCount 1
Remove-Item $logoutHeaders.FullName, $jar.FullName -Force
if ($logout -notmatch ' 30[123] ') { throw 'O logout não redirecionou.' }
$jar = New-TemporaryFile

Connect-BraseaDev
$again = Invoke-Hop 'http://localhost:5173/api/v1/identity/profiles/me' 'GET'
if ($again.Status -notmatch ' 200 ') { throw 'O perfil não sobreviveu ao novo login.' }
if ((Read-Field $again.Body 'id') -ne $id) { throw 'O novo login criou outro perfil.' }
if ((Read-Field $again.Body 'displayName') -ne 'Usuário da plataforma') { throw 'O nome atualizado não persistiu.' }
if ($again.Body -match 'Forno|organizationId|permissions') { throw 'A resposta inventou contexto empresarial.' }
Write-Output 'mesmo perfil apos logout e novo login'
Remove-Item $jar.FullName -Force
Write-Output 'Fluxo real de perfil concluído sem exibir segredos.'
