# BRASEA foundation verification.
# Distinguishes required foundation checks from future engineering dependencies.
# Exit 0: all required checks passed. Exit 1: one or more required checks failed.

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Continue'

$Root = Split-Path -Parent $PSScriptRoot
if (-not (Test-Path -LiteralPath (Join-Path $Root 'AGENTS.md'))) {
  $Root = (Get-Location).Path
}

$requiredFailures = 0
$futureNotes = 0

function Write-Check {
  param(
    [string]$Level,
    [string]$Status,
    [string]$Name,
    [string]$Detail
  )
  '{0,-8} {1,-6} {2} — {3}' -f $Level, $Status, $Name, $Detail
}

function Assert-RequiredPath {
  param([string]$Relative)
  $full = Join-Path $Root $Relative
  if (Test-Path -LiteralPath $full) {
    Write-Check 'REQUIRED' 'PASS' $Relative 'presente'
  } else {
    Write-Check 'REQUIRED' 'FAIL' $Relative 'ausente'
    $script:requiredFailures++
  }
}

function Get-ToolVersion {
  param([string]$Command, [string]$ArgumentList)
  try {
    $parts = @()
    if ($ArgumentList -and $ArgumentList.Trim().Length -gt 0) {
      $parts = $ArgumentList.Split(' ')
    }
    $raw = & $Command @parts 2>&1 | ForEach-Object {
      if ($_ -is [System.Management.Automation.ErrorRecord]) { $_.ToString() } else { $_ }
    } | Out-String
    if (-not $raw) { return $null }
    return ($raw -replace '\s+', ' ').Trim()
  } catch {
    return $null
  }
}

Write-Output "BRASEA verify-foundation"
Write-Output ("Root: {0}" -f $Root)
Write-Output ("When: {0:yyyy-MM-dd HH:mm}" -f (Get-Date))
Write-Output ""

Write-Output "== Arquivos essenciais =="
$requiredFiles = @(
  'AGENTS.md',
  'PROJECT_CONTEXT.md',
  'CURRENT_STATE.md',
  'ROADMAP.md',
  'README.md',
  '.gitignore',
  '.editorconfig',
  '.cursorignore',
  'docs/README.md',
  'docs/governance/package-import.json',
  'docs/governance/source-inventory.json',
  'docs/engineering/reports/BRASEA-ENG-001-RPT.md',
  'packages/brand-assets/README.md',
  'scripts/verify-foundation.ps1'
)
foreach ($path in $requiredFiles) { Assert-RequiredPath $path }

Write-Output ""
Write-Output "== Estrutura documental e de assets =="
$requiredDirs = @(
  '.cursor/rules',
  'apps',
  'assets/brand',
  'assets/creative',
  'assets/design-system',
  'docs/architecture',
  'docs/creative',
  'docs/design-system',
  'docs/governance',
  'docs/reference',
  'docs/source-packages',
  'docs/starter',
  'infra',
  'packages'
)
foreach ($path in $requiredDirs) { Assert-RequiredPath $path }

Write-Output ""
Write-Output "== Cursor Project Rules =="
$ruleNames = @(
  '00-project-context.mdc',
  '01-engineering-governance.mdc',
  '02-software-architecture.mdc',
  '03-backend-engineering.mdc',
  '04-frontend-engineering.mdc',
  '05-design-system.mdc',
  '06-creative-direction.mdc',
  '07-bloom-ai.mdc',
  '08-security-multitenancy.mdc',
  '09-testing-quality.mdc',
  '10-infrastructure-devops.mdc',
  '11-git-workflow.mdc'
)
foreach ($name in $ruleNames) {
  $relative = Join-Path '.cursor/rules' $name
  $full = Join-Path $Root $relative
  if (-not (Test-Path -LiteralPath $full)) {
    Write-Check 'REQUIRED' 'FAIL' $relative 'ausente'
    $requiredFailures++
    continue
  }
  $text = Get-Content -LiteralPath $full -Raw -Encoding UTF8
  $hasFrontMatter = $text -match '(?s)^---\r?\n.*?\r?\nalwaysApply:\s*(true|false)\r?\n'
  if ($hasFrontMatter) {
    Write-Check 'REQUIRED' 'PASS' $relative 'frontmatter alwaysApply presente'
  } else {
    Write-Check 'REQUIRED' 'FAIL' $relative 'frontmatter alwaysApply ausente ou inválido'
    $requiredFailures++
  }
}

Write-Output ""
Write-Output "== Git =="
Push-Location $Root
try {
  $inside = git rev-parse --is-inside-work-tree 2>$null
  if ($inside -eq 'true') {
    $branch = (git branch --show-current).Trim()
    $remote = (git remote get-url origin 2>$null)
    Write-Check 'REQUIRED' 'PASS' 'git-repo' ("branch={0}" -f $branch)
    if ($remote -eq 'https://github.com/michelesilva20/brasea.git') {
      Write-Check 'REQUIRED' 'PASS' 'git-remote' $remote
    } else {
      Write-Check 'REQUIRED' 'FAIL' 'git-remote' ("inesperado: {0}" -f $remote)
      $requiredFailures++
    }
  } else {
    Write-Check 'REQUIRED' 'FAIL' 'git-repo' 'não é um repositório Git'
    $requiredFailures++
  }
} finally {
  Pop-Location
}

$officialRoot = 'C:\projetos\brasea'
$commonGitDir = git -C $Root rev-parse --path-format=absolute --git-common-dir 2>$null
$officialGitDir = Join-Path $officialRoot '.git'
$linkedWorktree = $LASTEXITCODE -eq 0 -and $commonGitDir -and
  ([IO.Path]::GetFullPath($commonGitDir) -ieq $officialGitDir)
if ($Root -ieq $officialRoot -or $linkedWorktree) {
  Write-Check 'REQUIRED' 'PASS' 'workspace-path' $Root
} else {
  Write-Check 'REQUIRED' 'FAIL' 'workspace-path' ("atual={0}; esperado={1}" -f $Root, $officialRoot)
  $requiredFailures++
}

Write-Output ""
Write-Output "== Ferramentas obrigatórias da fundação =="
$gitVersion = Get-ToolVersion 'git' '--version'
if ($gitVersion) {
  Write-Check 'REQUIRED' 'PASS' 'git' $gitVersion
} else {
  Write-Check 'REQUIRED' 'FAIL' 'git' 'indisponível'
  $requiredFailures++
}

Write-Output ""
Write-Output "== Dependências futuras (não bloqueiam a fundação) =="
function Write-FutureTool {
  param([string]$Name, [string]$Command, [string]$ArgumentList, [string]$Expect)
  $version = Get-ToolVersion $Command $ArgumentList
  if ($version) {
    Write-Check 'FUTURE' 'INFO' $Name $version
  } else {
    Write-Check 'FUTURE' 'MISS' $Name ("ausente; necessário depois para {0}" -f $Expect)
    $script:futureNotes++
  }
}

Write-FutureTool 'java' 'java' '-version' 'backend'
Write-FutureTool 'maven' 'mvn' '--version' 'backend'
Write-FutureTool 'node' 'node' '--version' 'frontend'
Write-FutureTool 'npm' 'npm' '--version' 'frontend'
Write-FutureTool 'pnpm' 'pnpm' '--version' 'frontend'
Write-FutureTool 'docker' 'docker' '--version' 'ambiente local de testes'
Write-FutureTool 'docker-compose' 'docker' 'compose version' 'ambiente local de testes'
Write-FutureTool 'gh' 'gh' '--version' 'inspeção do GitHub'

Write-Output ""
Write-Output "== Resumo =="
if ($requiredFailures -eq 0) {
  Write-Output 'REQUIRED: PASS'
} else {
  Write-Output ("REQUIRED: FAIL ({0})" -f $requiredFailures)
}
Write-Output ("FUTURE missing notes: {0}" -f $futureNotes)
Write-Output 'Maven global ausente continua esperado; identity-service e gateway usam Maven Wrapper.'

if ($requiredFailures -gt 0) { exit 1 }
exit 0
