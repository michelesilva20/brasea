Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
. "$PSScriptRoot\infra-common.ps1"
Import-BraseaLocalEnv
if ([string]::IsNullOrWhiteSpace($env:BRASEA_DEV_USER_PASSWORD)) {
  throw 'Senha do usuário de desenvolvimento ausente.'
}

$jar = New-TemporaryFile

function Invoke-Hop {
  param([string]$Url, [string]$Method = 'GET', [string]$BodyFile)
  $headers = New-TemporaryFile
  $output = New-TemporaryFile
  $arguments = @('-sS', '-D', $headers.FullName, '-o', $output.FullName, '-c', $jar.FullName, '-b', $jar.FullName, '-X', $Method)
  if ($BodyFile) {
    $arguments += @('--data-binary', "@$BodyFile", '-H', 'Content-Type: application/x-www-form-urlencoded')
  }
  & curl.exe @arguments $Url | Out-Null
  $statusLine = (Get-Content -LiteralPath $headers.FullName -TotalCount 1)
  $location = ''
  foreach ($line in Get-Content -LiteralPath $headers.FullName) {
    if ($line -like 'Location:*') { $location = $line.Substring(9).Trim() }
  }
  $text = [System.IO.File]::ReadAllText($output.FullName)
  Remove-Item $headers.FullName, $output.FullName -Force
  return [pscustomobject]@{ Status = $statusLine; Location = $location; Body = $text }
}

function Resolve-Next([string]$Current, [string]$Location) {
  if ($Location -match '^https?://') { return $Location }
  $base = [Uri]$Current
  return ([Uri]::new($base, $Location)).AbsoluteUri
}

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
$hop = Invoke-Hop $current 'POST' $form.FullName
Remove-Item $form.FullName -Force

for ($i = 0; $i -lt 6 -and $hop.Location; $i++) {
  $current = Resolve-Next $current $hop.Location
  $hop = Invoke-Hop $current
}

$session = Invoke-Hop 'http://localhost:5173/api/v1/auth/session'
if ($session.Body -notmatch '"authenticated":true') { throw 'A sessão não foi estabelecida.' }
if ($session.Body -match 'access_token|refresh_token|id_token|eyJ') { throw 'A sessão expôs um token.' }
Write-Output 'login -> sessao autenticada sem token na resposta'

$whoami = Invoke-Hop 'http://localhost:5173/api/v1/identity/whoami'
if ($whoami.Body -notmatch 'brasea-identity') { throw 'O identity-service não validou a audiência.' }
if ($whoami.Body -match 'eyJ') { throw 'O whoami devolveu um token.' }
Write-Output 'whoami -> access token validado pelo identity-service'

$csrf = ''
foreach ($line in Get-Content $jar.FullName) {
  $parts = $line -split "`t"
  if ($parts.Length -ge 7 -and $parts[5] -eq 'XSRF-TOKEN') { $csrf = $parts[6] }
}
if ([string]::IsNullOrWhiteSpace($csrf)) { throw 'Cookie CSRF ausente.' }
$logoutHeaders = New-TemporaryFile
& curl.exe -sS -D $logoutHeaders.FullName -o NUL -c $jar.FullName -b $jar.FullName -X POST -H "X-XSRF-TOKEN: $csrf" 'http://localhost:5173/api/v1/auth/logout' | Out-Null
$logout = Get-Content $logoutHeaders.FullName -TotalCount 1
Remove-Item $logoutHeaders.FullName -Force
if ($logout -notmatch ' 30[123] ') { throw 'O logout não redirecionou.' }
Write-Output 'logout -> redirecionamento emitido'

$after = Invoke-Hop 'http://localhost:5173/api/v1/auth/session'
if ($after.Body -notmatch '"authenticated":false') { throw 'A sessão continuou ativa após o logout.' }
Write-Output 'logout -> sessao encerrada'
Remove-Item $jar.FullName -Force
Write-Output 'Fluxo real de login e logout concluído sem exibir segredos.'
