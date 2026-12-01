Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
. "$PSScriptRoot\infra-common.ps1"
Import-BraseaLocalEnv

$org = '0c17a22a-6d26-49cb-9d5b-847f26184ee8'
$unit = '8db9dae9-6249-416e-a9c1-4945290f4b5a'
$ownerJar = New-TemporaryFile
$mgrJar = New-TemporaryFile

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
  $location = ''
  $etag = ''
  foreach ($line in Get-Content $headerFile.FullName) {
    if ($line -like 'Location:*') { $location = $line.Substring(9).Trim() }
    if ($line -like 'ETag:*') { $etag = $line.Substring(5).Trim() }
  }
  $status = ((Get-Content $headerFile.FullName -TotalCount 1) -replace 'HTTP/\S+\s+', '' -replace '\s.*', '').Trim()
  $body = [System.IO.File]::ReadAllText($output.FullName)
  Remove-Item $headerFile.FullName, $output.FullName -Force
  return [pscustomobject]@{ Status = [int]$status; Location = $location; Body = $body; ETag = $etag }
}

function Resolve-Next([string]$Current, [string]$Location) {
  if ($Location -match '^https?://') { return $Location }
  return ([Uri]::new([Uri]$Current, $Location)).AbsoluteUri
}

function Connect-Role([string]$Jar, [string]$Username, [string]$Password) {
  $current = 'http://localhost:5173/oauth2/authorization/keycloak'
  $hop = Invoke-Hop -Jar $Jar -Url $current
  $current = Resolve-Next $current $hop.Location
  $hop = Invoke-Hop -Jar $Jar -Url $current
  if ($hop.Body -notmatch 'action="([^"]+)"') { throw "Formulário Keycloak ausente para $Username." }
  $action = [System.Net.WebUtility]::HtmlDecode($Matches[1])
  if ($action -notmatch '^https?://') { $action = Resolve-Next $current $action }
  $form = New-TemporaryFile
  [System.IO.File]::WriteAllText(
    $form.FullName,
    'username=' + [uri]::EscapeDataString($Username) + '&password=' + [uri]::EscapeDataString($Password) + '&credentialId=')
  $hop = Invoke-Hop -Jar $Jar -Url $action -Method 'POST' -BodyFile $form.FullName -ContentType 'application/x-www-form-urlencoded'
  Remove-Item $form.FullName -Force
  $current = $action
  for ($i = 0; $i -lt 8 -and $hop.Location; $i++) {
    $current = Resolve-Next $current $hop.Location
    $hop = Invoke-Hop -Jar $Jar -Url $current
  }
  foreach ($line in Get-Content $Jar) {
    $parts = $line -split "`t"
    if ($parts.Length -ge 7 -and $parts[5] -eq 'XSRF-TOKEN') { return $parts[6] }
  }
  throw "CSRF ausente para $Username."
}

function Invoke-Api([string]$Jar, [string]$Csrf, [string]$Url, [string]$Method = 'GET', [string]$Json, [string]$IfMatch) {
  $headers = @{
    Accept = 'application/json'
    'X-XSRF-TOKEN' = $Csrf
    'X-Correlation-Id' = "revoke-$(Get-Random)"
  }
  if ($IfMatch) { $headers['If-Match'] = $IfMatch }
  $bodyFile = $null
  if ($Json) {
    $bodyFile = New-TemporaryFile
    [System.IO.File]::WriteAllText($bodyFile.FullName, $Json)
  }
  try {
    return Invoke-Hop -Jar $Jar -Url $Url -Method $Method -BodyFile $(if ($bodyFile) { $bodyFile.FullName } else { $null }) -ContentType $(if ($Json) { 'application/json' } else { $null }) -Headers $headers
  } finally {
    if ($bodyFile) { Remove-Item $bodyFile.FullName -Force }
  }
}

$ownerCsrf = Connect-Role $ownerJar.FullName 'brasea.dev' $env:BRASEA_DEV_USER_PASSWORD
$mgrCsrf = Connect-Role $mgrJar.FullName 'brasea.gestor' $env:BRASEA_MANAGER_USER_PASSWORD

$before = Invoke-Api $mgrJar.FullName $mgrCsrf "http://localhost:5173/api/v1/operations/context?organizationId=$org&unitId=$unit"
if ($before.Status -ne 200) { throw "MANAGER deveria autorizar antes da suspensão. Status=$($before.Status)" }

$members = Invoke-Api $ownerJar.FullName $ownerCsrf "http://localhost:5173/api/v1/identity/organizations/$org/members"
$mid = $null
foreach ($match in [regex]::Matches($members.Body, '\{([^{}]*)\}')) {
  $object = $match.Groups[1].Value
  if ($object -match '"role":"MANAGER"' -and $object -match '"id":"([0-9a-f-]{36})"') {
    $mid = $Matches[1]
    break
  }
}
if (-not $mid) { throw 'Membership MANAGER não encontrado.' }

$detail = Invoke-Api $ownerJar.FullName $ownerCsrf "http://localhost:5173/api/v1/identity/organizations/$org/members/$mid"
$version = if ($detail.ETag) { $detail.ETag } elseif ($detail.Body -match '"version":(\d+)') { '"' + $Matches[1] + '"' } else { '"0"' }

$suspendBody = '{"role":"MANAGER","status":"SUSPENDED","unitIds":["' + $unit + '"]}'
$suspend = Invoke-Api $ownerJar.FullName $ownerCsrf "http://localhost:5173/api/v1/identity/organizations/$org/members/$mid" 'PATCH' $suspendBody $version
if ($suspend.Status -ne 200) { throw "Suspensão falhou com status $($suspend.Status)." }

$denied = Invoke-Api $mgrJar.FullName $mgrCsrf "http://localhost:5173/api/v1/operations/context?organizationId=$org&unitId=$unit"
if ($denied.Status -notin 403, 404) { throw "Após suspensão esperava 403/404 e veio $($denied.Status)." }

$version2 = if ($suspend.ETag) { $suspend.ETag } elseif ($suspend.Body -match '"version":(\d+)') { '"' + $Matches[1] + '"' } else { '"1"' }
$restoreBody = '{"role":"MANAGER","status":"ACTIVE","unitIds":["' + $unit + '"]}'
$restore = Invoke-Api $ownerJar.FullName $ownerCsrf "http://localhost:5173/api/v1/identity/organizations/$org/members/$mid" 'PATCH' $restoreBody $version2
if ($restore.Status -ne 200) { throw "Reativação falhou com status $($restore.Status)." }

$after = Invoke-Api $mgrJar.FullName $mgrCsrf "http://localhost:5173/api/v1/operations/context?organizationId=$org&unitId=$unit"
if ($after.Status -ne 200) { throw "Após reativação esperava 200 e veio $($after.Status)." }

Remove-Item $ownerJar.FullName, $mgrJar.FullName -Force
Write-Output "Revogação comprovada: before=200 suspend=$($suspend.Status) denied=$($denied.Status) restore=$($restore.Status) after=200"
exit 0
