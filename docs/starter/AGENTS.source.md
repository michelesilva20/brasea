# BRASEA — Engineering governance

Leia ARCHITECTURE.md, ADRS.md e CONTRACTS-DRAFT.md, além do PRD, UX Blueprint e Design System homologados. Preserve DEC-052–060. Não use Docker Compose em produção como requisito: VPS tradicional, systemd e artefatos versionados. Antes de alterar contratos, registre proposta e obtenha aprovação. Trabalhe em branches pequenas, com testes e evidências. Não faça merge/deploy sem aprovação. Não exponha secrets ou dados reais. Valide BOMs e versões por build. Priorize a fatia vertical operacional. Não declare implementação ou testes concluídos sem execução verificável.

## Execution priority
Start with the vertical slice in README.md. No more approval rounds for reversible implementation details. Preserve approved decisions; request owner approval for costs, scope changes, merge or production deployment. Report executed tests and blockers explicitly. Do not fabricate versions or build results. DEC-062 and DEC-063: governed hybrid intelligence and governed specialist agents. DEC-064 remains pending; do not block Operations development on it.
