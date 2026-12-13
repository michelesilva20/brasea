# BRASEA — Engineering OS

## Identidade
BRASEA (EMILABS) é um Food Service Operating System AI-native, com posicionamento The Modern Table. Não é um CRUD genérico nem um chatbot isolado.

## Escopo atual confirmado pela proprietária
A fundação (ENG-001) foi concluída. A missão BRASEA-ENG-002 (Authentication Experience) autoriza explicitamente, e somente, o frontend de autenticação: workspace pnpm, `apps/web`, `packages/{ui,design-tokens,brand-assets}`, Design System, testes e Storybook, **somente interface**. Continuam NÃO autorizados, até nova instrução explícita: autenticação real, Keycloak, backend ou API fictícia, sessão, rotas protegidas, microsserviços, landing page, módulos de negócio e deploy. Exceção explícita (29/11/2026): a proprietária autorizou o layout visual da plataforma (casca + Visão geral, inspirado em `Downloads\mockups`) como pré-visualização em `/preview/workspace`, somente interface, com dados de exemplo estáticos, sem sessão, rota protegida, API ou ligação com o login. No mesmo dia aprovou esse front para uso e pediu que o acesso (`/login` e recuperação) siga a mesma linguagem visual. A missão BRASEA-ENG-005 estendeu essa pré-visualização com casca navegável (`/preview/management/*`, `/preview/bloom` e busca local). Os destinos além da Visão geral apenas informam indisponibilidade. Não há sessão, rota protegida, API ou autorização no frontend. Esta restrição prevalece sobre orientações gerais de modo EXECUTION. A missão BRASEA-ENG-006 autoriza somente a fundação local: Maven Wrapper, Compose de desenvolvimento (PostgreSQL, Kafka em KRaft e Keycloak em `start-dev`) e o `identity-service` executável, com migration técnica e health check. A missão BRASEA-ENG-007 autoriza a fundação executável do gateway e a fronteira técnica do BFF: roteamento controlado, segurança com negação por padrão, correlation id e contratos do que está implementado. A missão BRASEA-ENG-008 autoriza a primeira autenticação real: realm Keycloak `brasea`, cliente confidencial do BFF, Authorization Code com PKCE S256, sessão no gateway, validação de access token no identity-service e a entrada React sem coleta de senha. A missão BRASEA-ENG-009 autoriza o perfil de negócio persistido no identity-service e a experiência Minha conta, sem substituir o Keycloak. A ENG-010 acrescenta organização, unidade e o vínculo OWNER no identity-service. A ENG-011 concluiu localmente o RBAC contextual da matriz `2026.11.30`. A ENG-012 torna `/app/workspace` a central autenticada: o catálogo separa permissão e disponibilidade, e Management, POS, Kitchen e Bloom continuam sem módulo operacional. `/preview/*` permanece demonstração separada da sessão. A ENG-013 autoriza a fundação do `operations-service`: Resource Server com audiência própria, banco independente, autorização empresarial consultando o Identity e TenantContext/RLS de fundação, sem produtos, estoque, receitas ou pedidos. Continuam fora de escopo convites, cobrança, o RAG, os módulos operacionais de negócio e o deploy. A produção permanece em VPS tradicional.

Workspace oficial: `C:\projetos\brasea`. Não usar `C:\projetos\dev\brasea` nem `C:\projetos\dev\brasea-engineering-os`.

Os cinco ZIPs fornecidos estão em `docs/source-packages`. O inventário completo, SHA-256 e mapeamento dos 50 arquivos originais extraídos estão em `docs/governance/package-import.json`. Assets em `assets/brand`, `assets/creative` e `assets/design-system`. Referências em `docs/architecture`, `docs/creative`, `docs/design-system` e `docs/starter`. Arquivos `AGENTS.source.md` são fontes históricas, não instruções operacionais adicionais. O exemplo Java, teste, script e workflow do Starter ficam apenas no ZIP; não extrair para execução. O Starter confirma DEC-062 e DEC-063, mantendo DEC-064 pendente; não contém detalhamento integral da fase AI ou das 63 decisões.

## Base integrada e abertura de missões

A BRASEA-ENG-020 autoriza consolidar e validar as entregas até ENG-019, incluindo WEB-001 e WEB-002, correções de integração, ambiente isolado, testes e documentação. A branch candidata é feat/eng-020-engineering-consolidation. Pedidos são a missão ENG-021. POS, Kitchen, Analytics, Bloom e publicação exigem missões próprias.

Antes de criar uma missão, confirme a base integrada autorizada pela proprietária com git fetch e git merge-base. Preserve a árvore de trabalho e as alterações de outros agentes. Use worktree vinculada ao repositório oficial quando for necessário isolar a execução. Valide contratos, testes e ambiente limpo e registre apenas evidências executadas. Mantenha a arquitetura, a identidade visual e a distinção entre entregas vigentes e referências históricas.

## Missão permanente
Execute engenharia a partir das decisões homologadas; não reinicie a concepção. Leia `PROJECT_CONTEXT.md`, `CURRENT_STATE.md`, `ROADMAP.md` e `docs/README.md` ao iniciar trabalho.

## Hierarquia das fontes
1. Instruções atuais da proprietária.
2. Decisões homologadas.
3. Documentos oficiais.
4. ADRs.
5. Especificações aprovadas.
6. Contexto permanente (`PROJECT_CONTEXT.md`).
7. Implementação existente.
8. Rascunhos.
9. Sugestões do agente.

Preserve os documentos em `docs/reference`. Trechos antigos sobre tecnologias ou identidade já substituídos por decisões posteriores não reabrem escolhas. Arquitetura: DEC-052–060. Design: DEC-044–050. Inteligência: DEC-062–063. DEC-064 está pendente.

## Documentos obrigatórios e lacunas
Obrigatórios neste repositório: `AGENTS.md`, `PROJECT_CONTEXT.md`, `CURRENT_STATE.md`, `ROADMAP.md`, `docs/README.md`, Bíblias e kits em `docs/reference`, `docs/architecture`, `docs/design-system`, `docs/creative`, `docs/starter`.

Ainda não recuperados: Product Bible, PRD, registro integral das 63 decisões, detalhamento da fase AI e originais DOCX de algumas bíblias (há extrações de texto). Não invente esse conteúdo. Opções D da estratégia AI e do ecossistema Bloom foram informadas como escolhidas, sem especificação recuperada.

## Arquitetura
Cinco serviços independentes: identity, operations, production, analytics, bloom; um gateway-bff. Maven por serviço; pnpm workspaces para JavaScript. Domain, application, ports e adapters por contexto. Não criar compartilhamento de entidades ou consultas entre bancos. Operations mantém pedidos, catálogo, receitas e estoque no mesmo limite transacional.

## Regras backend
Java 25 LTS, Spring, Maven por serviço, hexagonal. Versões concretas de Spring Boot, Cloud e AI só com evidência da documentação oficial. Transações no limite do caso de uso; valores monetários em decimal. O Maven global continua ausente. O `identity-service` e o `gateway` usam o Maven Wrapper com Apache Maven 3.10.2.

## Regras frontend
React, TypeScript, Vite, pnpm, organização por feature (DEC-059). Estado remoto: TanStack Query; local: Zustand; formulários: React Hook Form + Zod. Sessão pelo BFF: sem tokens no navegador. Não implementar telas sem missão explícita e referência criativa homologada (ENG-002 cobre apenas login e recuperação de acesso, a partir de BRASEA-CRE-001).

## Segurança e multi-tenancy
Negar acesso por padrão. Tenant = organização; contexto de unidade validado no servidor. BFF/OIDC com PKCE; tokens no servidor, cookies seguros e CSRF. Não implementar endpoint próprio que receba senha do Keycloak. RLS como defesa adicional. Nunca versionar segredos ou dados reais.

## Inteligência artificial
Bloom L0–L3: observar, analisar, recomendar e preparar proposta para aprovação humana. Sem compras autônomas, SQL livre ou HTML executável. Evidências, isolamento de RAG e autorização de ferramentas obrigatórios. IA indisponível não bloqueia a operação essencial. Sem provedores ou modelos definitivos enquanto DEC-064 estiver pendente.

## Invariantes operacionais
Reserva atômica de todos os ingredientes; consumo ao autorizar início; cancelar antes libera, após consumo não repõe automaticamente. Outbox/Inbox e consumidores idempotentes. Preço e versão da receita preservados no pedido. Nenhuma confirmação offline.

## Direção criativa e tokens
Interface em Poppins (instrução da proprietária, 29/11/2026). O kit oficial continua registrando Plus Jakarta Sans e não é sobrescrito. Paleta institucional (marca): Brasa `#A92E23`, Terracota `#E46C42`, Creme `#F6E9D3`, Carvão `#242321`. Aplicar logos originais, nunca redesenhar. Bloom tem quatro pétalas. Expressões Immersive, Balanced e Functional conforme contexto. Movimento reduzido e meta WCAG 2.2 AA. Não gerar substitutos de assets.

Tokens de marca não se confundem com tokens semânticos da aplicação:
- Carvão `#242321` permanece cor institucional e token de superfície escura.
- `#191817` é o canvas escuro semântico da aplicação (`assets/design-system/semantic.dark.json`).
- Não sobrescrever os JSON oficiais dos kits. Fonte: `assets/design-system/*.json` e `assets/creative/tokens/`.

## Estrutura do monorepo
Estrutura-alvo (diretórios criados somente quando necessários): `apps/{web,landing}`, `services/{gateway,identity-service,operations-service,production-service,analytics-service,bloom-service}`, `packages/{ui,design-tokens,brand-assets,api-client}`, `contracts/{openapi,events,schemas}`, `infra/*`, `docs/*`. Hoje existem documentação, assets, configuração, `apps/web`, `packages/{ui,design-tokens,brand-assets}`, `services/identity-service`, `services/gateway`, `services/operations-service` e `contracts/openapi`. Regras detalhadas em `.cursor/rules/` (00–11); elas referenciam este arquivo e não o substituem.

## Convenções Git
Branches `feat/`, `fix/`, `docs/`, `chore/`, `refactor/`, `test/`, `ci/`, `release/`. Conventional Commits. Sem force push, sem commit direto na main, push/merge só com autorização.

Toda missão que modifica arquivos inspeciona o Git, usa a branch da base que contém o trabalho vigente, commita em incrementos coerentes durante a evolução, revisa o diff, confere a ausência de segredos, atualiza `CURRENT_STATE.md` e o roadmap quando houver avanço, e registra branch e commits no relatório. Não há commit vazio. Push, merge e deploy continuam dependentes de autorização.

## Política de testes
Relatar somente resultados executados, com comando e evidência. A fundação não implementa fluxos de negócio.

## Restrições de publicação
Não realizar deploy em produção nem contratar serviços. Não alegar funcionalidade, integração, segurança ou CI validadas sem execução e evidências.

## Início de missão
Ler `AGENTS.md`, `PROJECT_CONTEXT.md`, `CURRENT_STATE.md`, a regra do Cursor aplicável, os docs relevantes e `git status`.

## Encerramento de missão
Revisar o diff, executar `scripts/verify-foundation.ps1` e demais verificações aplicáveis, registrar resultados reais, atualizar `CURRENT_STATE.md`/`ROADMAP.md`, checar ausência de segredos. Builds de serviços só quando o serviço existir e a missão autorizar desenvolvimento.
