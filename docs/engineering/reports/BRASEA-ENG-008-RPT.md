# BRASEA-ENG-008 — Relatório de execução

Status: concluída localmente, com publicação bloqueada. Data: 29/11/2026.

A primeira autenticação real da BRASEA funciona no ambiente local. O Keycloak autentica, o gateway guarda a sessão e o identity-service valida o access token. Não há organização, unidade, permissão nem produto pronto para produção.

## Workspace e Git

- Workspace: `C:\projetos\brasea`.
- Branch de origem: `feat/eng-007-gateway-bff`.
- Commit-base: `5dc2486`. Ele contém a ENG-007. A base não foi `origin/main` (`8ff0bd7`).
- Branch: `feat/eng-008-authentication-integration`.
- Remote: `https://github.com/michelesilva20/brasea.git`, privado. Sem push, merge ou deploy.

Commits desta missão, do mais antigo ao mais novo:

| Commit | Mensagem |
| --- | --- |
| `5948db5` | `feat(keycloak): provisionar o realm local e o tema de acesso` |
| `a1e6c77` | `feat(gateway): integrar o authorization code e a sessao do BFF` |
| `a1f66b9` | `feat(identity): validar access tokens da audiencia autorizada` |
| `2b09cec` | `feat(contracts): descrever sessao, logout e o sujeito autenticado` |
| `d977959` | `feat(web): consultar a sessao e proteger a area autenticada` |

Commit de documentação: `7943eff`. O commit seguinte apenas registra este hash no relatório.

## Origem canônica

A origem escolhida é `http://localhost:8180` para o Keycloak e `http://localhost:5173` para o navegador. O gateway continua em `127.0.0.1:8080`. O Vite encaminha `/api`, `/oauth2` e `/login/oauth2` para esse gateway. `localhost` e `127.0.0.1` não foram misturados no issuer, no callback nem no cookie. A validação de issuer permanece ligada.

URLs verificadas em 29/11/2026:

| Verificação | URL | Resultado |
| --- | --- | --- |
| Keycloak ready | `http://127.0.0.1:9190/health/ready` | 200 |
| Discovery | `http://127.0.0.1:8180/realms/brasea/.well-known/openid-configuration` | issuer `http://localhost:8180/realms/brasea` e S256 |
| JWKS | `http://127.0.0.1:8180/realms/brasea/protocol/openid-connect/certs` | 200 |
| Identity | `http://127.0.0.1:8081/actuator/health` | 200 |
| Gateway | `http://127.0.0.1:8080/actuator/health` | 200 |
| Mailpit | `http://127.0.0.1:8025/readyz` | 200 |
| Sessão anônima | `http://localhost:5173/api/v1/auth/session` | `authenticated: false` |
| Autorização | `http://localhost:5173/oauth2/authorization/keycloak` | `code_challenge`, `code_challenge_method=S256`, `state` e `nonce` |

## Realm e cliente

O realm `brasea` está em `infra/keycloak/realm/brasea-realm.json`. O script `scripts/provision-keycloak.ps1` cria o realm quando ele não existe e reconcilia a configuração quando ele já existe. O volume do Keycloak não foi apagado. O realm master não recebe usuários da aplicação.

- Idioma padrão: pt-BR.
- Cadastro público: desligado.
- Recuperação de senha: ligada.
- Força bruta: ligada, com cinco falhas.
- Política de senha: 12 caracteres, dígito, minúscula, maiúscula, especial e diferente do usuário.
- `sslRequired: none` vale só para este HTTP local.

O cliente confidencial é `brasea-gateway`. Direct Access Grants, fluxo implícito, device flow e service account estão desligados. PKCE S256 é exigido. A única redirect URI é `http://localhost:5173/login/oauth2/code/keycloak`. A única web origin é `http://localhost:5173`. O pós-logout é `http://localhost:5173/login`. O segredo do cliente fica em `infra/compose/.env`, fora do Git, e o JSON versionado só tem o marcador `${BRASEA_GATEWAY_CLIENT_SECRET}`.

O usuário sintético é `brasea.dev`, com e-mail `brasea.dev@localhost`. A senha também fica só no `.env`. Ele não é administrador do Keycloak e não representa uma organização.

A audiência adicional do access token é `brasea-identity`. O ID token continua destinado ao cliente `brasea-gateway` e não passa na validação do identity-service.

## Fluxo, sessão e cookies

O gateway é cliente OAuth2 reativo. O PKCE entra por `OAuth2AuthorizationRequestCustomizers.withPkce()`, porque o cliente confidencial não o recebe automaticamente. A autorização ao vivo incluiu `code_challenge_method=S256`, `state` e `nonce`. O callback oficial do Spring Security concluiu o login.

A sessão é WebSession em memória, com timeout de 30 minutos. Depois da autenticação, o identificador é rotacionado por `WebSession.changeSessionId()`. Não é sessão distribuída e não há Redis.

O cookie `BRASEA_SESSION` está configurado como HttpOnly, SameSite=Lax, Path=/ e Secure desligado. Secure desligado existe apenas em `application-local.yml`. O perfil de teste não liga o OIDC e não herda essa escolha para HTTPS.

O CSRF permanece ligado. O cookie `XSRF-TOKEN` é legível pelo JavaScript. O logout é `POST /api/v1/auth/logout`, com o cabeçalho `X-XSRF-TOKEN` ou o campo `_csrf`. Pedido sem token e pedido com token trocado receberam 403 nos testes do gateway.

`GET /api/v1/auth/session` devolve `authenticated: false` sem sujeito quando não há sessão. Com sessão, devolve `authenticated`, `subject` e `displayName`. A resposta ao vivo não continha access token, refresh token, ID token nem `eyJ`. `Cache-Control` é `no-store`.

## Propagação e validação

O filtro de correlação continua removendo `Authorization`, `Cookie`, `X-User-Id`, `X-Organization-Id`, `X-Unit-Id`, `Forwarded` e `X-Forwarded-*` recebidos do navegador. A rota `GET /api/v1/identity/whoami` só existe com OIDC ligado e usa TokenRelay. `GET /api/v1/identity/foundation` continua a sonda pública de health e não prova JWT.

O identity-service valida issuer `http://localhost:8180/realms/brasea`, assinatura RS256, expiração, not-before e a audiência `brasea-identity`. Os testes recusam token ausente, expirado, com issuer errado, com audiência de ID token, com assinatura inválida, com not-before futuro e emitido pelo realm master ou por outro realm. Um `X-User-Id` enviado pelo cliente não autentica. A consulta ao vivo de whoami devolveu a audiência `brasea-identity` e não devolveu o token.

O logout do navegador respondeu 302 para `http://localhost:8180/realms/brasea/protocol/openid-connect/logout`. O Keycloak devolveu o navegador a `http://localhost:5173/login`. A sessão seguinte estava anônima. O logout não revoga access tokens JWT já emitidos.

## Frontend

`/login` preserva a composição aprovada e aponta para `/oauth2/authorization/keycloak`. Não há campo de senha nessa rota. O formulário antigo permanece como fixture de teste e não é montado. `/forgot-password` aponta para o mesmo início, e a recuperação efetiva acontece no Keycloak.

`/app` e `/app/workspace` exigem sessão. Sem sessão ou com sessão expirada, a interface volta ao login. Se o gateway não responde, a tela informa que a sessão não pôde ser consultada. A área autenticada diz que o contexto empresarial ainda não está disponível e não apresenta o Forno 27 como organização autorizada. `/preview/workspace` continua demonstração, sem vínculo com a sessão.

A consulta usa `fetch` com `credentials: 'include'`. TanStack Query não foi adicionado. Nenhum token entra em `localStorage`, `sessionStorage` ou cookie legível, além do cookie CSRF, que é intencional.

## Tema

O tema `brasea` herda o tema clássico `keycloak`. Ele aplica a paleta, o logotipo oficial e a Poppins vendida a partir de `@fontsource/poppins@5.3.0`, licença OFL. A fonte computada no formulário foi `Poppins, "Segoe UI", sans-serif`. No esquema escuro, o canvas medido foi `rgb(25, 24, 23)`, que é `#191817`.

Os rótulos ficam acima dos campos. Os rótulos flutuantes do React não foram replicados, porque o template pai do Keycloak não foi substituído. A fotografia gastronômica não foi copiada para o tema. A licença dela continua pendente.

A rolagem horizontal do formulário foi 0 em 1920×1080, 1440×900, 1366×768, 1024×768, 768×1024, 390×844, 375×667 e 320×640. O Axe da suíte cobriu a entrada React. O tema do Keycloak não passou pelo Axe, e não houve teste com leitor de tela. Não há declaração de conformidade WCAG.

## Recuperação

Mailpit `axllent/mailpit:v1.27.1` escuta em `127.0.0.1:8025` e `127.0.0.1:1025`. O realm aponta o SMTP para `mailpit:1025`. O fluxo oficial, a partir de “Esqueci minha senha”, exibiu a orientação de que uma mensagem chegaria. O Mailpit passou de 0 para 1 mensagem. O assunto foi “Redefinir senha”, o destinatário foi `brasea.dev@localhost` e o corpo continha a ação de redefinição. A mensagem foi apagada em seguida. O link não foi consumido e a senha de desenvolvimento não mudou.

## Testes executados

- `services/gateway`: `.\mvnw.cmd -B verify` — 17 testes, 1 ignorado (`GatewayIdentityLiveIT`), BUILD SUCCESS.
- `services/identity-service`: `.\mvnw.cmd -B verify` — 4 testes, BUILD SUCCESS. O aviso 401 do Flyway continua e não é falha.
- `pnpm typecheck`, `pnpm lint`, `pnpm format:check` e `pnpm tokens:check` — sem erros.
- `pnpm test` — 13 arquivos, 143 testes, todos passaram.
- `pnpm test:e2e` — a primeira suíte completa ficou em 65 passaram e 1 falhou, porque o cookie CSRF legível aparecia em `localhost:4173`. A asserção passou a proibir `BRASEA_SESSION`, o segredo sintético e `eyJ`. A repetição completa ficou em 66/66.
- `pnpm build` — entrada `index` 367,41 kB (117,18 kB gzip) e CSS 75,54 kB (12,85 kB gzip).
- `pnpm build-storybook` — concluído em `packages/ui/storybook-static`.
- `scripts/verify-foundation.ps1` — REQUIRED PASS.
- `scripts/verify-auth.ps1` e `scripts/verify-auth-login.ps1` — concluídos sem imprimir segredo. O segundo foi repetido depois dos commits de código.

Um linter OpenAPI dedicado não foi executado. O contrato foi conferido contra os caminhos exercitados. O workflow de backend não rodou no GitHub. Não há script shell gêmeo executado; o caminho executado foi PowerShell.

## Creative QA

As capturas estão em `docs/engineering/evidence/BRASEA-ENG-008/`. A primeira imagem de logout tinha 7.494 bytes e foi recapturada: a página final é `http://localhost:5173/login`, com o título “Bom ter você aqui.”, e o arquivo ficou com 572.092 bytes. Nenhuma captura contém a senha real. A senha incorreta usada na evidência é o literal `senha-incorreta`.

O contraste dos selos do painel não foi alterado e continua dívida técnica. As capturas históricas da ENG-002 foram restauradas depois do e2e e não entraram no diff.

## Quality gate

| Critério | Resultado | Evidência |
| --- | --- | --- |
| CA-001 | PASS | Branch `feat/eng-008-authentication-integration`. |
| CA-002 | PASS | Base `5dc2486`, não `origin/main`. |
| CA-003 | PASS | Java 25.0.4.1, Boot 4.2.0, Cloud 2026.0.0, Gateway 5.1.0 e Keycloak 26.8.2 mantidos. |
| CA-004 | PASS | Volumes preservados. Mailpit acrescentado. Outros projetos não foram interrompidos. |
| CA-005 | PASS | Discovery do realm `brasea`. |
| CA-006 | PASS | Cliente confidencial `brasea-gateway`. |
| CA-007 | PASS | `scripts/provision-keycloak.ps1` reexecutável. |
| CA-008 | PASS | Segredos só no `.env` ignorado. |
| CA-009 | PASS | Uma redirect URI explícita. |
| CA-010 | PASS | Direct Access Grants desligado. |
| CA-011 | PASS | Cadastro público desligado. |
| CA-012 | PASS | Login real até a sessão autenticada. |
| CA-013 | PASS | `code_challenge_method=S256` na autorização ao vivo. |
| CA-014 | PASS | `state` presente e callback aceito. |
| CA-015 | PASS | `nonce` presente e callback aceito. |
| CA-016 | PASS | Callback estabeleceu a sessão. |
| CA-017 | PASS | WebSession com sujeito real, não um booleano isolado. |
| CA-018 | PASS | `BRASEA_SESSION` HttpOnly. |
| CA-019 | PASS | Secure desligado apenas no perfil HTTP local. |
| CA-020 | PASS | SameSite=Lax. |
| CA-021 | PASS | CSRF ausente ou inválido recebe 403. Logout válido redireciona. |
| CA-022 | PASS | `changeSessionId()` no sucesso da autenticação, e o login real passou por esse handler. |
| CA-023 | PASS | A resposta de sessão não contém token. |
| CA-024 | PASS | Resource server no identity-service. |
| CA-025 | PASS | Issuer errado recusado no teste e issuer do realm aceito ao vivo. |
| CA-026 | PASS | Assinatura inválida recusada. |
| CA-027 | PASS | Token expirado recusado. |
| CA-028 | PASS | Audiência `brasea-identity` exigida. ID token recusado. |
| CA-029 | PASS | Whoami ao vivo pela rota com TokenRelay. |
| CA-030 | PASS | Headers não confiáveis removidos antes do encaminhamento. |
| CA-031 | PASS | Whoami protegido respondeu com a audiência e sem token. |
| CA-032 | PASS | A interface consulta `GET /api/v1/auth/session`. |
| CA-033 | PASS | `/app` e `/app/workspace` exigem sessão. |
| CA-034 | PASS | `/preview/workspace` permanece demonstração. |
| CA-035 | PASS | HTTP 401 vira estado expirado e volta ao login. |
| CA-036 | PASS | Logout passa pelo Keycloak e a sessão seguinte é anônima. |
| CA-037 | PASS | E2E e o script de login não encontram token no armazenamento da interface. |
| CA-038 | PASS | `/login` não coleta senha. |
| CA-039 | PASS | A área autenticada informa que o contexto empresarial não existe. |
| CA-040 | PASS | Tema `brasea` no Keycloak. |
| CA-041 | PASS | Paleta, logotipo e composição preservados. Rótulos flutuantes não foram replicados no Keycloak. |
| CA-042 | PASS | Fonte computada Poppins. |
| CA-043 | PASS | Captura clara do login. |
| CA-044 | PASS | Canvas escuro `rgb(25, 24, 23)`. |
| CA-045 | PASS | Sem rolagem horizontal nos viewports pedidos. |
| CA-046 | PASS | Axe na entrada React e estrutura do tema verificada. Sem declaração integral de WCAG. |
| CA-047 | PASS | Capturas em `docs/engineering/evidence/BRASEA-ENG-008/`. |
| CA-048 | PASS | Gateway, 17 testes e 1 ignorado. |
| CA-049 | PASS | Identity, 4 testes. |
| CA-050 | PASS | 143 testes de unidade e 66 e2e. |
| CA-051 | PASS | Login real pelo script e pelo navegador. |
| CA-052 | PASS | Logout real pelo script e pelo navegador. |
| CA-053 | PASS | Contrato atualizado e caminhos exercitados. Sem linter OpenAPI dedicado. |
| CA-054 | PASS | `pnpm build` e `pnpm build-storybook`. |
| CA-055 | PASS | Evidências produzidas, sem senha real. |
| CA-056 | PASS | Mensagem local capturada e apagada. A senha não foi trocada. |
| CA-057 | PASS | Commits incrementais desta missão. |
| CA-058 | PASS | `CURRENT_STATE.md`. |
| CA-059 | PASS | `ROADMAP.md`. |
| CA-060 | PASS | Diff sem `.env` e sem o PNG sem licença. |
| CA-061 | PASS | Nenhum push. |
| CA-062 | PASS | Nenhum merge. |
| CA-063 | PASS | Nenhum deploy. |
| CA-064 | PASS | Este relatório. |

## Limitações

- A sessão do BFF é memória local. Não serve para mais de uma instância.
- O logout não invalida access tokens JWT já emitidos.
- A recuperação enviou a mensagem ao Mailpit, mas o link não foi usado.
- O tema do Keycloak não reproduz os rótulos flutuantes do React.
- A fotografia gastronômica continua fora do tema e com licença pendente.
- O contraste dos selos do painel continua pendente.
- Não há perfil de negócio, organização, unidade, RBAC nem RLS.
- A CI não rodou no GitHub.
- A publicação continua sem autorização.

## Processos deixados no ar

Identity em `127.0.0.1:8081`, gateway em `127.0.0.1:8080`, Vite em `localhost:5173`, Keycloak em `8180`, Mailpit em `8025` e `1025`, PostgreSQL em `5438` e Kafka em `9092`. Nenhum volume foi apagado.

## Próxima missão

BRASEA-ENG-009 — Identity Service Domain Foundation. Não iniciada. Ela deve associar o subject do Keycloak a um perfil BRASEA. Organização e unidade continuam fora desta entrega.
