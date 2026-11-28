# Estado atual — BRASEA

Atualizado em 28/11/2026. Missão: BRASEA-ENG-001-FIX.

## Local e Git

- Workspace oficial: `C:\projetos\brasea`.
- Os caminhos `C:\projetos\dev\brasea` e `C:\projetos\dev\brasea-engineering-os` não são o workspace vigente.
- Remote privado: https://github.com/michelesilva20/brasea (`visibility=PRIVATE`, confirmado via GitHub CLI; conta `michelesilva20`, sem exposição de token).
- Branch: `chore/engineering-foundation` (base `main` `8ff0bd7`). Sem push/merge.
- GitHub CLI autenticado no keyring; protocolo Git HTTPS; escopos do token não impressos.

## Código e testes

- Código de aplicação: nenhum.
- Testes existentes: nenhum. Testes executados: nenhum, além de `scripts/verify-foundation.ps1`.
- Funcionalidades de negócio: não iniciadas.

## Fundação

- Cinco ZIPs originais em `docs/source-packages`; SHA-256 em `docs/governance/package-import.json`.
- 50 arquivos originais extraídos sem alteração de bytes.
- Starter (exemplo Java, teste, script, workflow) permanece só no ZIP.
- Regras Cursor 00–11 em `.cursor/rules/`. Formato `.mdc` conferido contra https://cursor.com/docs/rules (Always Apply, globs, Apply Intelligently).
- `scripts/verify-foundation.ps1` existe e foi executado em 28/11/2026 18:34. Resultado: `REQUIRED: PASS`, exit 0. Única nota futura: Maven ausente.

## Tokens

Paleta institucional inalterada. JSON oficiais dos kits não foram editados.
- Carvão `#242321`: marca e superfície escura.
- `#191817`: canvas escuro semântico da aplicação.

## Documentos ainda não recuperados

Product Bible; PRD; registro integral das 63 decisões; detalhamento da fase AI / DEC-064; originais DOCX de várias bíblias (há extrações em `docs/reference/`). Lista em `docs/README.md`.

## Ambiente

- Git 2.55.0. Windows. Java Temurin 25.0.4.1 LTS. Node 24.16.0. npm 11.13.0. pnpm 9.15.4. Docker 29.5.3. Compose v5.1.4. gh 2.96.0.
- Maven: ausente. Dependência futura de missões backend; não instalado nesta missão.

## Próxima missão

BRASEA-CRE-001 — Authentication Creative Direction (ChatGPT).
