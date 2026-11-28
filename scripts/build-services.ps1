param([switch]$Offline)
$ErrorActionPreference = 'Stop'
$taskRoot = Split-Path -Parent $PSScriptRoot
$mavenCommand = Get-Command mvn.cmd -ErrorAction SilentlyContinue
if ($mavenCommand) { $mavenPath = $mavenCommand.Source }
else {
  $mavenCache = Join-Path $env:USERPROFILE '.m2/wrapper/dists/apache-maven-3.9.16'
  $mavenPath = Get-ChildItem -LiteralPath $mavenCache -Filter mvn.cmd -Recurse -File -ErrorAction SilentlyContinue | Select-Object -First 1 -ExpandProperty FullName
}
if (-not $mavenPath) { throw 'Instale Maven 3.6.3+ ou disponibilize mvn.cmd no PATH.' }
foreach ($service in 'identity','operations','production','analytics','bloom','gateway-bff') {
  $arguments = @('-B', '-ntp', '-f', (Join-Path $taskRoot "services/$service/pom.xml"), 'verify')
  if ($Offline) { $arguments += '-o' }
  & $mavenPath @arguments
  if ($LASTEXITCODE -ne 0) { throw "Build falhou: $service (exit $LASTEXITCODE)" }
}

