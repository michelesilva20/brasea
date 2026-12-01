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

$gateway = 'http://127.0.0.1:8080'
$organizationId = '0c17a22a-6d26-49cb-9d5b-847f26184ee8'
$unitCentro = '8db9dae9-6249-416e-a9c1-4945290f4b5a'
$unitNorte = '213fdb78-a37b-44e0-b343-fed7594ba070'
$foreignOrg = '23824780-2975-4f38-857e-f9b148c06be2'

function Get-Session([string]$Username, [string]$Password) {
  $jar = New-TemporaryFile
  $loginPage = & curl.exe -sS -c $jar.FullName -b $jar.FullName "$gateway/oauth2/authorization/keycloak" -w '%{url_effective}' -o NUL
  if ($loginPage -notmatch 'realms/brasea') {
    throw "Redirecionamento de login inesperado."
  }
  $html = & curl.exe -sS -c $jar.FullName -b $jar.FullName $loginPage
  if ($html -notmatch 'action="([^"]+)"') {
    throw 'Formulário Keycloak não encontrado.'
  }
  $action = [System.Net.WebUtility]::HtmlDecode($Matches[1])
  & curl.exe -sS -c $jar.FullName -b $jar.FullName -X POST $action `
    -H 'Content-Type: application/x-www-form-urlencoded' `
    --data-urlencode "username=$Username" `
    --data-urlencode "password=$Password" `
    -o NUL -w '%{http_code}' | Out-Null
  $session = Get-Content -LiteralPath $jar.FullName | Where-Object { $_ -match 'BRASEA_SESSION' }
  if (-not $session) {
    throw "Sessão BRASEA_SESSION ausente para $Username."
  }
  $csrf = (Get-Content -LiteralPath $jar.FullName | Where-Object { $_ -match 'XSRF-TOKEN' } | Select-Object -Last 1)
  $csrfValue = if ($csrf) { ($csrf -split '\s+')[-1] } else { '' }
  return @{ Jar = $jar.FullName; Csrf = $csrfValue }
}

function Invoke-Context([hashtable]$Session, [string]$Query, [int]$Expected) {
  $headers = @('-H', "X-Correlation-Id=smoke-$(Get-Random)")
  if ($Session.Csrf) {
    $headers += @('-H', "X-XSRF-TOKEN=$($Session.Csrf)")
  }
  $output = New-TemporaryFile
  $code = & curl.exe -sS -c $Session.Jar -b $Session.Jar @headers `
    -o $output.FullName -w '%{http_code}' `
    "$gateway/api/v1/operations/context?$Query"
  $body = [System.IO.File]::ReadAllText($output.FullName)
  Remove-Item -LiteralPath $output.FullName -Force
  if ([int]$code -ne $Expected) {
    throw "Esperado $Expected e recebido $code para $Query. Corpo omitido se contiver segredo."
  }
  return $body
}

Write-Output 'Smoke Operations: autenticando papéis...'
$owner = Get-Session 'brasea.dev' $env:BRASEA_DEV_USER_PASSWORD
$manager = Get-Session 'brasea.gestor' $env:BRASEA_MANAGER_USER_PASSWORD
$cashier = Get-Session 'brasea.caixa' $env:BRASEA_CASHIER_USER_PASSWORD
$kitchen = Get-Session 'brasea.kitchen' $env:BRASEA_KITCHEN_USER_PASSWORD

$ownerBody = Invoke-Context $owner "organizationId=$organizationId" 200
if ($ownerBody -notmatch 'catalog.read') { throw 'OWNER sem catalog.read.' }

$managerBody = Invoke-Context $manager "organizationId=$organizationId&unitId=$unitCentro" 200
if ($managerBody -notmatch 'catalog.read') { throw 'MANAGER sem catalog.read na unidade atribuída.' }

Invoke-Context $manager "organizationId=$organizationId&unitId=$unitNorte" 403 | Out-Null
Invoke-Context $cashier "organizationId=$organizationId&unitId=$unitCentro" 403 | Out-Null
Invoke-Context $kitchen "organizationId=$organizationId&unitId=$unitNorte" 403 | Out-Null
Invoke-Context $owner "organizationId=$foreignOrg" 403 | Out-Null

Remove-Item -LiteralPath $owner.Jar, $manager.Jar, $cashier.Jar, $kitchen.Jar -Force -ErrorAction SilentlyContinue
Write-Output 'Smoke Operations: autorização entre serviços aprovada para os quatro papéis.'
exit 0
