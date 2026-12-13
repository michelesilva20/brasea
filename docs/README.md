# Documentação BRASEA

[Relatório da ENG-020](engineering/reports/BRASEA-ENG-020-RPT.md)

[Panorama do projeto](engineering/panorama-do-projeto.md) — inventário da implementação, estado das branches, lacunas e resultados da execução local de 13/12/2026.

## Pacotes e referências originais

- source-packages/: cinco ZIPs originais íntegros, preservados para consulta.
- architecture/: seis documentos do Engineering Kit; AGENTS.source.md é referência histórica.
- design-system/: documentação original do Design System Kit; JSONs em assets/design-system/.
- creative/: orientações originais do Creative Kit; SVGs e tokens em assets/creative/.
- starter/: README e instruções originais do Starter, preservadas como referências.
- reference/: Bíblias de arquitetura, design e UX recuperadas anteriormente em texto; marca e criação como extrações DOCX sem imagens.
- engineering/: relatórios de missão (`reports/`), evidências visuais (`evidence/`) e `design-system-foundation.md` (tokens, componentes, tema e motion implementados).
- governance/package-import.json: integridade, inventário completo dos ZIPs e mapeamento dos 50 arquivos extraídos.
- governance/source-inventory.json: identidades e estado de incorporação das fontes.

As instruções atuais da proprietária e o AGENTS.md da raiz prevalecem. Arquivos AGENTS.source.md não autorizam iniciar código. O Starter contém exemplo Java, teste, script e workflow: permanecem exclusivamente no ZIP, sem ativação ou execução. Documentos antigos que dizem “aguardando homologação” foram preservados sem edição editorial.

O Starter confirma DEC-062 — Governed Hybrid Intelligence e DEC-063 — Governed Specialist Agents; DEC-064 está pendente conforme seu README.

## Documentos oficiais ainda não recuperados

Não inventar conteúdo para preencher estas lacunas:

| Documento | Status |
| --- | --- |
| Product Bible | Ausente dos ZIPs e deste checkout |
| Product Requirements Document (PRD) | Ausente |
| Escopo do MVP em documento próprio | Ausente; resumo em `PROJECT_CONTEXT.md` |
| Registro integral das 63 decisões (DEC-001–063) | Ausente; DEC-052–063 constam de fontes de arquitetura/Starter |
| Detalhamento da fase AI / DEC-064 | Ausente; DEC-064 pendente |
| Originais DOCX de Brand Bible e Creative Bible | Não importados; há extração de texto em `docs/reference/` |
| Originais DOCX de Architecture, Design System e UX Bibles | Status `text-recovered-original-not-imported` em `docs/governance/source-inventory.json` |
