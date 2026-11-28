$ErrorActionPreference = 'Stop'
$taskRoot = Split-Path -Parent $PSScriptRoot
foreach ($path in 'AGENTS.md','PROJECT_CONTEXT.md','CURRENT_STATE.md','ROADMAP.md','pnpm-workspace.yaml','docs/governance/source-inventory.json') {
  if (-not (Test-Path -LiteralPath (Join-Path $taskRoot $path))) { throw "Arquivo ausente: $path" }
}
foreach ($service in 'identity','operations','production','analytics','bloom','gateway-bff') {
  [xml]$pom = Get-Content -Raw -LiteralPath (Join-Path $taskRoot "services/$service/pom.xml")
  if ($pom.project.artifactId -ne $service) { throw "ArtifactId inconsistente: $service" }
}
$package = Get-Content -Raw -LiteralPath (Join-Path $taskRoot 'package.json') | ConvertFrom-Json
if (-not $package.private) { throw 'Workspace deve permanecer privado.' }
$null = Get-Content -Raw -LiteralPath (Join-Path $taskRoot 'docs/governance/source-inventory.json') | ConvertFrom-Json
Write-Output 'Fundação: referências, configuração e seis projetos Maven consistentes. Integrações não verificadas por este script.'

