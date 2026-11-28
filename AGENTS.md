# BRASEA — Engineering OS

## Escopo atual confirmado pela proprietária
Somente criação e organização do repositório. NÃO iniciar desenvolvimento de código, scaffolds, testes de aplicação ou serviços até nova instrução explícita. Esta restrição prevalece sobre orientações gerais de modo EXECUTION abaixo. O bootstrap iniciado durante a implantação foi retirado.

Os cinco ZIPs fornecidos estão em docs/source-packages. O inventário completo, SHA-256 e mapeamento dos 50 arquivos originais extraídos estão em docs/governance/package-import.json. Assets em assets/brand, assets/creative e assets/design-system. Referências em docs/architecture, docs/creative, docs/design-system e docs/starter. Arquivos AGENTS.source.md são fontes históricas, não instruções operacionais adicionais. O exemplo Java, teste, script e workflow do Starter ficam apenas no ZIP; não extrair para execução. O Starter confirma DEC-062 e DEC-063, mantendo DEC-064 pendente; não contém detalhamento integral da fase AI ou das 63 decisões.

## Missão permanente
Execute engenharia a partir das decisões homologadas; não reinicie a concepção. Leia PROJECT_CONTEXT.md, CURRENT_STATE.md, ROADMAP.md e docs/README.md ao iniciar trabalho.

## Fontes e precedência
Instruções atuais da proprietária prevalecem. Preserve os documentos em docs/reference; trechos antigos sobre tecnologias ou identidade já substituídos por decisões posteriores não reabrem escolhas. Arquitetura: DEC-052–060. Design: DEC-044–050. O registro integral de 63 decisões, Product Bible, PRD e detalhamento da fase AI não foram recuperados nesta implantação: não invente seu conteúdo. Opções D da estratégia AI e ecossistema Bloom foram informadas como escolhidas, sem especificação recuperada.

## Arquitetura
Cinco serviços independentes: identity, operations, production, analytics, bloom; um gateway-bff. Maven por serviço; pnpm workspaces para JavaScript. Domain, application, ports e adapters por contexto. Não criar compartilhamento de entidades ou consultas entre bancos. Operations mantém pedidos, catálogo, receitas e estoque no mesmo limite transacional.

## Invariantes
Negar acesso por padrão. Tenant=organização, contexto de unidade validado no servidor. Reserva atômica de todos os ingredientes; consumo ao autorizar início; cancelar antes libera, após consumo não repõe automaticamente. Outbox/Inbox e consumidores idempotentes. Preço e versão da receita preservados no pedido. Nenhuma confirmação offline. IA indisponível não bloqueia a operação essencial.

## Segurança e IA
BFF/OIDC com PKCE; tokens no servidor, cookies seguros e CSRF. Não implementar endpoint próprio que receba senha do Keycloak. RLS como defesa adicional. Nunca versionar segredos ou dados reais. Bloom L0–L3: observar, analisar, recomendar e preparar proposta para aprovação humana; sem compras autônomas, SQL livre ou HTML executável. Evidências, isolamento de RAG e autorização de ferramentas obrigatórios.

## Identidade
Plus Jakarta Sans. Brasa #A92E23, Terracota #E46C42, Creme #F6E9D3, Carvão #242321. Aplicar logos originais, nunca redesenhar. Bloom tem quatro pétalas. Expressões Immersive, Balanced e Functional conforme contexto. Movimento reduzido e meta WCAG 2.2 AA. Kits ainda pendentes de importação: não gerar substitutos.

## Trabalho e verificação
Use branches e mudanças revisáveis após fundação. A missão BRASEA-IMP-001 autorizou commits e publicação iniciais. Não realizar deploy em produção nem contratar serviços. Não alegar funcionalidade, integração, segurança ou CI validada sem execução e evidências. Atualize CURRENT_STATE.md com bloqueios e próximo passo. Rode scripts/verify-foundation.ps1 e builds dos serviços alterados. A fundação não implementa fluxos de negócio.


## Estrutura do monorepo e regras por dom�nio
Estrutura-alvo (diret�rios criados somente quando necess�rios): apps/{web,landing}, services/{gateway,identity-service,operations-service,production-service,analytics-service,bloom-service}, packages/{ui,design-tokens,brand-assets,api-client}, contracts/{openapi,events,schemas}, infra/*, docs/*. Hoje existem apenas documenta��o, assets e configura��o. Regras detalhadas e carregadas por contexto em `.cursor/rules/` (00�11); elas referenciam este arquivo e n�o o substituem.
Backend: Java 25, Spring, Maven por servi�o, hexagonal. Frontend: React/TypeScript/Vite/pnpm, por feature. Testes: somente resultados executados. Git: branches `feat|fix|docs|chore|refactor|test/`, Conventional Commits, sem force push, sem commit na main, push/merge s� com autoriza��o.
In�cio de miss�o: ler AGENTS.md, PROJECT_CONTEXT.md, CURRENT_STATE.md, regra do Cursor aplic�vel, docs relevantes e `git status`. Encerramento: revisar diff, verificar, atualizar CURRENT_STATE.md/ROADMAP.md, checar segredos.
Nota: `scripts/verify-foundation.ps1` citado acima n�o existe no reposit�rio atual (removido com o bootstrap); n�o alegar sua execu��o.
