Set-StrictMode -Version Latest

function Get-BraseaRoot {
  $root = Split-Path -Parent $PSScriptRoot
  if (-not (Test-Path -LiteralPath (Join-Path $root 'AGENTS.md'))) {
    throw "Workspace BRASEA não encontrado a partir de $PSScriptRoot"
  }
  return $root
}

function Get-BraseaComposeArguments {
  $root = Get-BraseaRoot
  $project = Join-Path $root 'infra\compose'
  $file = Join-Path $project 'compose.yaml'
  $envFile = Join-Path $project '.env'
  if (-not (Test-Path -LiteralPath $envFile)) {
    throw "Arquivo infra/compose/.env ausente. Execute scripts/local-secrets.ps1"
  }
  return @(
    '--project-directory', $project,
    '--env-file', $envFile,
    '-f', $file
  )
}

function Import-BraseaLocalEnv {
  $envFile = Join-Path (Get-BraseaRoot) 'infra\compose\.env'
  if (-not (Test-Path -LiteralPath $envFile)) {
    throw "Arquivo infra/compose/.env ausente. Execute scripts/local-secrets.ps1"
  }
  foreach ($line in Get-Content -LiteralPath $envFile) {
    if ($line -match '^\s*#' -or $line -match '^\s*$') { continue }
    $parts = $line -split '=', 2
    if ($parts.Count -ne 2 -or [string]::IsNullOrWhiteSpace($parts[0])) {
      throw "Linha inválida em infra/compose/.env"
    }
    Set-Item -Path "Env:$($parts[0].Trim())" -Value $parts[1]
  }
}
