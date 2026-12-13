# BRASEA-ENG-020 — Engineering Consolidation & Recovery

Data de referência: 13/12/2026. Branch candidata: `feat/eng-020-engineering-consolidation`. Worktree de validação: `C:\projetos\brasea-eng-020`.

## 1. Resultado

A branch reúne a landing WEB-001, o acesso WEB-002, o Workspace aprovado e os módulos operacionais até ENG-019. A consolidação foi executada em worktree ligada ao repositório oficial, com dependências reinstaladas pelo lockfile e PostgreSQL criado em volume novo. A decisão de promover essa branch como base oficial depende da revisão e dos gates registrados abaixo.

## 2. Repositório e estratégia

A árvore original roda na branch `feat/brasea-web-002-authentication-experience`, observada em `bd15215`. O arquivo local `apps/web/vite.live.local.ts` permaneceu na árvore original. O merge de dois pais `6de48f7` integrou `d33983c` (ENG-019). A base comum é `0771d0a`, também a referência observada de `origin/main`. As linhas tinham 7 e 23 commits exclusivos. `git merge-base --is-ancestor` confirmou ENG-017 `5f1750c` e ENG-018 `0d9b553` como ancestrais de ENG-019. Os PRs históricos #4 a #7 existiam no inventário remoto. A main local estava em `647170d`.

Os conflitos textuais ficaram em `CURRENT_STATE.md` e `ROADMAP.md`. A resolução reuniu a cronologia operacional, a landing, o acesso e a casca autenticada. A revisão subsequente acrescentou à sidebar os três destinos novos usando as permissões existentes. O papel KITCHEN retém o acesso a fichas previsto pela matriz, sem entrada em custos ou cardápio. A landing e o tema Keycloak são idênticos à base visual no Git.

## 3. Arquitetura e contratos

Gateway/BFF, Identity e Operations usam Java 25, Spring Boot 4.2.0 e Maven Wrapper 3.10.2. O Gateway usa Spring Cloud 2026.0.0 e Operations usa Spring Modulith 2.2.0 na verificação modular. O frontend usa React 19.3.1, TypeScript 6.0.3, Vite 8.4.0, pnpm 9.15.4 e Storybook. PostgreSQL 18.7, Kafka 4.4.0, Keycloak 26.8.2 e Mailpit 1.27.1 rodam no Compose. Spring AI, pgvector, Production, Analytics, Bloom operacional e eventos de negócio seguem planejados.

Dez contratos OpenAPI passam no lint. Permanecem 23 avisos, sendo dez de licença ausente, nove de ausência de resposta 4xx e quatro de ausência de 2xx. Licença exige definição do projeto. Os avisos de status são de documentação ou estilo nos contratos atuais, inclusive operações de diagnóstico e redirecionamento. Acrescentar respostas sem comprovação mudaria o contrato documentado. Gateway continua com rotas por método e TokenRelay. A autorização de negócio é decidida nos serviços.

## 4. Banco e execução limpa

O projeto Compose `brasea-eng-020` criou volumes próprios de PostgreSQL e Kafka. O Compose original foi pausado para liberar portas canônicas e seus volumes foram preservados. O primeiro arranque do Keycloak ultrapassou o limite de espera de quatro minutos sob carga. O serviço terminou o bootstrap e a repetição de `infra-up.ps1` confirmou os quatro containers saudáveis. O realm, os clientes e os usuários sintéticos foram provisionados pelos scripts do repositório.

A worktree começou sem artefatos Maven. Flyway aplicou Identity V1–V6 e Operations V1–V7. A consulta a `flyway_schema_history` confirmou 13 versões com checksum e sucesso. Nenhuma migration histórica foi alterada. O ensaio incremental parametrizado V4→V7 e V6→V7 passou com dados sintéticos de catálogo gravados pelo papel de aplicação. Os três serviços voltaram a responder `UP` depois de reiniciados e o Identity retornou as organizações sintéticas persistidas. Após reiniciar também o PostgreSQL dedicado, conferi a persistência no Operations. As contagens de produtos, versões de ficha, custos, itens de cardápio e movimentos permaneceram 3/3/3/3/3. Gateway, Identity e Operations responderam UP novamente.

## 5. Verificação funcional e de segurança

| Área | Resultado observado |
| --- | --- |
| OIDC e sessão | `verify-auth.ps1` confirmou issuer, JWKS, PKCE S256, state e nonce. `verify-auth-login.ps1` confirmou sessão, validação de token pelo Identity e logout. O ensaio Chromium conferiu HttpOnly em `BRASEA_SESSION`. |
| CSRF | Os testes do Gateway passaram e as escritas e o logout reais usaram o cabeçalho CSRF. |
| Recuperação | Mailpit recebeu a solicitação do usuário sintético, o link permitiu redefinir a senha, a autenticação com a nova senha passou e o link reutilizado foi rejeitado. Expiração por tempo ficou pendente. |
| Workspace e conta | Chromium confirmou Workspace, Minha conta, Empresa, Unidades e Equipe com sessão real. O perfil e as organizações foram criados pelo Gateway. |
| Catálogo, ingredientes e estoque | Cenário criou categorias, ingrediente, produto e entrada de 2 kg. As seis rotas correspondentes renderizaram. |
| Fichas técnicas | Criou ficha, salvou rascunho com ingrediente, quantidade e etapa e publicou a versão pelo Gateway. |
| Custos e cardápio | Registrou custo, adicionou o produto, aplicou preço de R$ 25,00, conferiu margem de R$ 22,50, pausou e retomou. As telas de ficha, custos e cardápio renderizaram com sessão real. |
| Tenants e unidades | O smoke autenticado conferiu ausência do produto na outra organização e cardápio vazio na segunda unidade. Testes Java cobrem decisões de acesso, ativos de outra organização, unidade e contextos RLS. `identity_app` e `operations_app` verificados sem SUPERUSER e BYPASSRLS. O smoke navegador usou OWNER. Os quatro papéis têm cobertura automatizada de backend, com matriz `2026.12.11`. |
| Kafka | `kafka-smoke.ps1` passou, publicou e consumiu uma mensagem sintética e removeu o tópico temporário. |

O cenário funcional usou chamadas aos contratos reais via sessão do navegador, seguidas de visitas às telas. A criação dos registros foi exercitada pela API, com formulário e apresentação cobertos pelas suítes de frontend. O teste do script inline continua monitorando credenciais, armazenamento e rede. A exceção remove exclusivamente a expressão da rota pública antes da busca textual.

## 6. Gates executados

| Verificação | Resultado |
| --- | --- |
| Maven Gateway | 31 passaram, 1 ignorado. `mvnw.cmd -B verify` exit 0. |
| Maven Identity | 39 passaram. `mvnw.cmd -B verify` exit 0. |
| Maven Operations | 189 passaram no gate completo. O teste incremental foi ampliado depois e executado separadamente nas duas versões de origem, 2/2. A variante V6 já estava na suíte completa. |
| TypeScript, ESLint e tokens | Exit 0 no gate de consolidação. |
| Builds | App, landing pré-renderizada e Storybook com exit 0. |
| Playwright | App 66/66. Landing 13/13 em preview novo. O primeiro ensaio da landing encontrou um servidor dev antigo na mesma porta. |
| Vitest | 272/272 em 35 arquivos. O gate passou com dois workers e limites explícitos para a navegação assíncrona. |
| OpenAPI e fundação | Dez contratos válidos com 23 avisos. `verify-foundation.ps1` retornou REQUIRED PASS na worktree vinculada. |
| CI | Workflow recebeu TypeScript, lint, tokens, Vitest, builds, Storybook e Playwright. A execução remota depende do PR e da permissão de push. |

## 7. Preservação visual e documental

As suítes cobriram desktop, tablet, mobile, claro/escuro, navegação por teclado, movimento reduzido, overflow e verificações axe pontuais. Capturas novas estão em [evidence/BRASEA-ENG-020](../evidence/BRASEA-ENG-020/). HTML pré-renderizado, FAQ e metadados existentes da landing passaram no navegador. Domínio, canonical definitivo, páginas legais, destino comercial e publicação permanecem pendentes. A vitrine HTML independente do Design System não foi localizada entre os arquivos versionados. Existe Storybook. A comprovação da licença da fotografia de acesso e a auditoria ampla de WCAG 2.2 AA continuam pendentes.

Os cinco kits são originais preservados. Os cinco SHA-256 conferem com o inventário versionado. As Bíblias de Arquitetura, Design System e UX estão em cópias de texto. Marca e Criação contam com extrações derivadas. Arquitetura e Starter fornecem referências parciais às decisões. Product Bible, PRD, escopo formal do MVP, registro integral DEC-001–063, especificações completas de Bloom/IA e originais DOCX continuam ausentes. DEC-064 permanece pendente. A documentação da base integrada foi atualizada. Fontes originais mantidas sem alteração.

## 8. Commits, riscos e prontidão

- `6de48f7` merge histórico das linhas operacional e visual.
- `17f29d9` navegação integrada, asserção de credenciais e CI.
- `3061475` documentação da base e verificação de worktree vinculada.
- `b9a0b83` asserção de cardápio no escopo da sidebar.
- `86677a2` migração incremental e capturas.
- `bf8d58f` diagnóstico do carregamento inicial de Produtos. A tentativa de pré-carregamento foi substituída na sequência.
- `a7c611f` limites explícitos para a renderização assíncrona na suíte.
- `0e08dbe` relatório de consolidação e validação.

Nenhum P0 foi observado nos ensaios concluídos. **P1:** revisão e gate remoto para promoção da base. **P2:** sessão em memória, expiração de recuperação sem ensaio e smoke de navegador de múltiplos papéis pendente. **P3:** avisos documentais de contrato e pendências visuais e de publicação listadas acima.

A ENG-021 tem uma base candidata com catálogo, estoque, fichas, custos e cardápio executados. A base oficial fica condicionada à revisão da candidata. A ENG-021 permanece futura.

### Fechamento

A rodada de diagnóstico com dois workers registrou 266 aprovações e seis timeouts. As asserções foram preservadas. A repetição com janelas explícitas para as rotas assíncronas aprovou os 272 testes. A revisão automática de permissões bloqueou a ação que incluía push, por exigir autorização explícita e confirmação do destino remoto. Push, PR draft e CI remoto aguardam essa autorização.
## 9. Revisão da candidata antes do push

A candidata de referência era 4217055, com árvore limpa. O remoto autorizado foi confirmado como michelesilva20/brasea no GitHub. A API informou visibilidade PUBLIC, diferente da referência histórica a um remoto privado. Após o fetch, origin/main continuou em 0771d0a, ancestral da candidata e sem commits exclusivos em relação a ela. Os heads dos PRs #4, #5, #6 e #7 também são ancestrais. A árvore original continuou em bd15215 com seu arquivo Vite local não rastreado.

A revisão cobriu o histórico a publicar, padrões de segredos e as capturas PNG acrescentadas pelas linhas integradas. As capturas de acesso e Keycloak mostram campos vazios. A captura histórica do perfil usa endereço de localhost. Credenciais, cookies e tokens ficaram fora do diff e das imagens revisadas. O cartão histórico de catálogo nessa captura mostra “undefined” no mock. Ele é evidência da casca anterior e o catálogo autenticado foi validado separadamente no ambiente integrado. A comprovação da licença da foto de acesso continua pendente para publicação do produto.

- GatewayIdentityLiveIT é opt-in (BRASEA_GATEWAY_LIVE=true), pois exige Identity em 127.0.0.1:8081. Usa usuário simulado e verifica encaminhamento e correlation ID. O smoke OIDC com serviços reais cobriu sessão, validação no Identity e logout por outro caminho.
- Os seis erros na rodada Vitest sob carga vieram de deadlines de teste ou espera de headings. As asserções foram preservadas. As janelas são agora 15 s para o teste e 10 s para esperas de UI. A repetição passou com 272 testes. Contenção pode voltar em runners lentos e os limites maiores podem retardar o diagnóstico de um carregamento quebrado.
- Os 4 avisos de 2xx estão no POST de fundação negado por método e nos três fluxos de redirecionamento do Gateway (logout, início OAuth e callback). Os 9 avisos de 4xx cobrem seis health checks, a leitura de sessão anônima e os dois endpoints GET do fluxo OAuth. A modelagem de erros de callback, quando aplicável, requer validação de contrato própria para documentar o retorno observado.
- O ensaio integrado executou operações pelo Gateway com sessão Chromium e depois abriu as telas. A cobertura Playwright e Vitest verificou navegação e interações nas respectivas suítes. O ensaio real não percorreu todos os formulários como um operador.
- O ensaio de navegador com OWNER confirma o caminho administrativo e a separação de dados entre contextos desse ator. O backend cobre a matriz dos quatro papéis. Continua pendente validar fluxos de navegador com os demais papéis e suas restrições por unidade.
- A sessão em memória é perdida ao reiniciar o Gateway e não é compartilhada entre réplicas. Em execução com múltiplas instâncias, requisições podem perder o vínculo com a sessão ou o estado transitório do login. O modo atual é adequado à validação local de uma instância. Disponibilidade e continuidade de sessão são pendências para produção.
