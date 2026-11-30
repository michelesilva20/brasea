Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
. "$PSScriptRoot\infra-common.ps1"
Import-BraseaLocalEnv

function Assert-Status([string]$Name, [string]$Url, [int]$Expected) {
  $code = & curl.exe -sS -o NUL -w '%{http_code}' $Url
  if ($code -ne "$Expected") { throw "$Name respondeu $code em $Url" }
  Write-Output "$Name $Url -> $code"
}

Assert-Status 'keycloak-ready' 'http://127.0.0.1:9190/health/ready' 200
$discovery = & curl.exe -sS 'http://127.0.0.1:8180/realms/brasea/.well-known/openid-configuration'
if ($discovery -notmatch '"issuer":"http://localhost:8180/realms/brasea"') {
  throw 'Issuer do realm brasea divergente.'
}
if ($discovery -notmatch 'S256') { throw 'PKCE S256 não anunciado.' }
Write-Output 'discovery http://localhost:8180/realms/brasea -> issuer confirmado'
Assert-Status 'jwks' 'http://127.0.0.1:8180/realms/brasea/protocol/openid-connect/certs' 200
Assert-Status 'identity-health' 'http://127.0.0.1:8081/actuator/health' 200
Assert-Status 'gateway-health' 'http://127.0.0.1:8080/actuator/health' 200
Assert-Status 'mailpit' 'http://127.0.0.1:8025/readyz' 200

$jar = New-TemporaryFile
$session = & curl.exe -sS -c $jar.FullName 'http://localhost:5173/api/v1/auth/session'
if ($session -notmatch '"authenticated":false') { throw "Sessão anônima inesperada." }
Write-Output 'session anonima -> authenticated false'

$headers = New-TemporaryFile
& curl.exe -sS -D $headers.FullName -o NUL -c $jar.FullName -b $jar.FullName 'http://localhost:5173/oauth2/authorization/keycloak' | Out-Null
$location = (Select-String -Path $headers.FullName -Pattern '^Location: ' | Select-Object -First 1).Line
Remove-Item $headers.FullName -Force
if ($location -notmatch 'code_challenge=') { throw 'A autorização não enviou code_challenge.' }
if ($location -notmatch 'code_challenge_method=S256') { throw 'A autorização não exigiu S256.' }
if ($location -notmatch 'state=') { throw 'A autorização não enviou state.' }
if ($location -notmatch 'nonce=') { throw 'A autorização não enviou nonce.' }
Write-Output 'authorization -> PKCE S256, state e nonce presentes'

Remove-Item $jar.FullName -Force
Write-Output 'Verificação de autenticação local concluída sem exibir segredos.'
