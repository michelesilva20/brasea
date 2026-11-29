# BRASEA — Authentication Experience Redesign Report

Missão: BRASEA-ENG-002-R01. Direção criativa: **Gastronomic Signature — Gastronomic Gallery + Signature Minimalism**. Data: 29/11/2026. Branch: `refactor/authentication-gastronomic-signature` (base `feat/authentication-experience`). Escopo: somente interface; nenhuma autenticação real, sessão, token, API ou backend.

## 1. Resumo executivo

A composição rejeitada (painel vermelho dominante, Bloom central, círculos, linhas, quadrados sobrepostos, frase editorial, botão de pausa) foi removida. A tela agora é um canvas contínuo (`#FAF7F1` claro / `#191817` escuro), sem cartões nem divisórias, com dois grupos: à esquerda uma fotografia vertical (3:4, cantos arredondados) com **uma** Signature Petal Terracota sobreposta (pétala oficial do Bloom) e uma forma de fundo suave; à direita o logo oficial acima do formulário funcional. A engenharia existente (React, TypeScript, Vite, pnpm, ThemeProvider, tokens, React Router, RHF + Zod, componentes compartilhados, Storybook, testes) foi preservada.

A fotografia foi **colocada pela proprietária** em `assets/photography/` durante a missão (`Costela Braseada com Purê Cremoso.png`, 1086 × 1448). Foi convertida para `authentication-gastronomic-editorial.webp` (137 KB, sem recorte nem filtro) e integrada. **Autoria e licença dependem de confirmação da proprietária** (ver §14). O PNG original permanece no disco e não foi versionado.

## 2. Problemas da implementação anterior

- Painel vermelho dominante (~55% da largura) e composição geométrica pesada (Bloom central, círculos concêntricos, linhas diagonais, quadrados sobrepostos).
- Frase editorial grande, textos institucionais e botão de pausa competindo com o formulário.
- Animações contínuas.
- Logo no painel editorial (mono claro sobre Brasa) e não junto ao formulário; ausência de fotografia gastronômica.
- Resultado visualmente distante do mockup (rejeitado pela proprietária).

## 3. Alterações realizadas

- Novo layout em CSS Grid com áreas nomeadas: marca, composição, formulário; contêiner máx. 90 rem, margens fluidas, coluna do formulário até 480 px, grupo alinhado ao topo da fotografia (estável entre `/login` e `/forgot-password`), centralizado verticalmente.
- Fotografia (`object-cover`, raio fluido 24–40 px, proporção 3:4 reservada, `fetchpriority="high"`, sem lazy) e fallback com placeholder identificado.
- Signature Petal: um `<path>` com o traçado oficial de `assets/creative/svg/bloom.svg`, rotação 90°, Terracota, sem linhas/textura/sombra.
- Forma de fundo: círculo Creme/elevado no canto superior esquerdo, parcialmente fora da tela, `aria-hidden`.
- Logo oficial acima do formulário (170–180 px no desktop, 140–180 px no mobile): principal no claro, negativo no escuro.
- Tipografia: overline 12 px/700/0,22 em; título fluido 42–48 px (32 px abaixo de 360 px)/700/−0,04 em; lead 17–19 px; nota 13 px.
- Campos 56 px, raio 8 px, borda 1 px (inclusive erro), padding 20 px, estados padrão/hover/foco/preenchido/erro/desabilitado/autofill; anel de foco do contêiner só com `:focus-visible` (sem anel duplo).
- Botão 54 px, 17 px/700, largura total, seta que desloca 3 px no hover (desligada em movimento reduzido); claro Brasa + branco, escuro Terracota + Carvão.
- Controle de tema no canto superior direito (44 × 44 px, borda discreta, raio 8 px).
- Tokens: removidos `--brasea-editorial-*`; botão lg 54 px, campo 56 px, coluna do formulário 480 px (tokens derivados pendentes de homologação).

## 4. Componentes preservados

`ThemeProvider` e persistência (`brasea.theme`), roteamento (`/` → `/login`, `/forgot-password`, 404), `LoginForm`/`ForgotPasswordForm` (lógica, RHF + Zod, feedback "integração indisponível", sem envio), `PasswordInput`, `FormField`, `Alert`, `Logo` (API e seleção de variante), `Spinner`, `useFocusHeading`, `usePageTitle`, `useDemoDelay`, skip link, pipeline de tokens, Storybook, testes de domínio.

## 5. Componentes modificados / criados / removidos

- Criados: `AuthenticationArtwork`, `GastronomicImage`, `graphics/SignaturePetal`, `AuthenticationBrand`.
- Reescritos: `AuthLayout`, `graphics/geometry.ts` (somente a pétala), `Reveal` (reduced motion, durações).
- Ajustados: `LoginPage`, `ForgotPasswordPage`, `NotFoundPage`, `LoginForm`, `ForgotPasswordForm`, `Button`, `Input`, `FormField` (`hideRequiredMarker`), `IconButton` (variante `subtle`), `ThemeToggle`, `Typography` (`title`, `lead`, `small`, overline), `base.css` (autofill), gerador de tokens.
- Removidos: `EditorialPanel`, `graphics/EditorialComposition`, `styles/editorial.css`, tokens editoriais, controle de pausa.

## 6. Assets utilizados

| Asset | Uso |
| --- | --- |
| `assets/brand/` (logo principal e negativo originais) | Logo acima do formulário, sem filtro ou redesenho |
| `assets/creative/svg/bloom.svg` (traçado da pétala) | Signature Petal (conferido por teste) |
| `assets/photography/authentication-gastronomic-editorial.webp` | Fotografia (derivada do PNG fornecido; licença a confirmar) |
| `assets/photography/Costela Braseada com Purê Cremoso.png` | Original da proprietária; não versionado |
| Plus Jakarta Sans (Fontsource, OFL-1.1) | Tipografia (inalterada) |

O mockup não foi recortado nem usado como imagem de fundo.

## 7. Decisões visuais

Grupo único de conteúdo alinhado ao topo da fotografia (como no mockup) para que o logo não "salte" entre login e recuperação; fotografia com altura entre 40 rem e 42 rem para acomodar o grupo funcional sem deslocar a composição; pétala sobreposta (~37% da largura da foto, extravasando ~9% à direita e ~4% abaixo); sem asterisco de obrigatório (a obrigatoriedade segue em `aria-required`); em mobile a forma de fundo é removida e a fotografia vira faixa horizontal de 140–200 px.

## 8. Implementação dos temas

Tokens semânticos existentes (canvas `#191817`, surface `#242321`, elevated `#302E2B`, borda `#514C46` na superfície, texto Creme, primário Terracota, on-primary Carvão). A mesma fotografia nos dois temas, sem filtro de inversão; forma de fundo escura de baixo contraste; pétala Terracota mantida; logo negativo oficial; troca de tema com transição seletiva de 250 ms.

## 9. Motion design

Sequência única (~1 s, só opacidade/transform): fotografia (fade + subida 14 px, 600 ms; zoom 1,025 → 1 em 900 ms), pétala (500 ms, atraso 180 ms), logo (350 ms, atraso 300 ms), overline/título/lead/campos/link/botão/nota (400 ms, escalonados a cada 45 ms a partir de 340 ms). Sem parallax, rastreamento do mouse, zoom infinito, rotação ou pulso. `prefers-reduced-motion`: sem deslocamento, escala ou sequência (conteúdo imediato), mantendo feedback funcional. A sequência foi verificada por código e por testes (ausência de animações infinitas; estado final imediato em movimento reduzido); os tempos não foram medidos quadro a quadro.

## 10. Responsividade

Desktop largo/padrão/notebook: duas colunas (foto à esquerda, formulário à direita). Abaixo de 1024 px: coluna única na ordem logo → faixa fotográfica → título → descrição → formulário → recuperação → botão → nota, com a coluna do conteúdo limitada a 480 px. Validado sem rolagem horizontal em 1920×1080, 1440×900, 1366×768, 1024×768, 768×1024, 430×932, 390×844, 375×667 e 320×640, em `/login` e `/forgot-password`.

## 11. Testes executados e resultados

Todos executados em 29/11/2026 na branch de revisão.

| Comando | Resultado |
| --- | --- |
| `pnpm tokens:check` | OK ("Tokens atualizados") |
| `pnpm typecheck` | OK |
| `pnpm lint` | OK |
| `pnpm format:check` | OK |
| `pnpm test` (Vitest) | 124/124 em 10 arquivos |
| `pnpm test:e2e` (Playwright, Chromium) | 63/63 (45 funcionais/a11y + 18 capturas) |
| `pnpm build` | OK; JS 560,6 kB (182,3 kB gzip), CSS 36,5 kB; aviso Vite de chunk > 500 kB (inalterado); WebP emitido em `dist/assets` |
| `pnpm build-storybook` | OK |
| `./scripts/verify-foundation.ps1` | `REQUIRED: PASS` |
| Varredura de segredos (padrões chave/token/segredo) | Sem achados; única "senha" é a sintética `SenhaSintetica#123` já usada no teste de privacidade |

Cobertura funcional verificada: renderização; validação de formulário vazio e de e-mail inválido; alternância de senha; navegação para recuperação e retorno; troca e persistência de tema; ausência de flash de tema; teclado (ordem: skip link → tema → e-mail → senha → alternar senha → esqueci minha senha → botão) e foco visível; movimento reduzido; ausência de rolagem horizontal (18 combinações); carregamento da fotografia e fallback (testes unitários cobrem imagem, falha de carregamento e `src={null}`; o e2e valida o estado real da imagem); composição geométrica (foto à esquerda, 3:4, logo acima do formulário, pétala sobreposta, controle de tema no canto); preservação da composição ao navegar; microinteração do botão (deslocamento de 0 a 3 px); ausência de animações infinitas; privacidade das credenciais (nenhuma requisição externa, corpo, armazenamento, cookie ou log com a senha); axe-core (WCAG 2.x A/AA, claro e escuro, login/recuperação/erro) sem violações.

**Regressões e testes alterados.** Nenhum teste foi apagado por conveniência. Foram substituídos somente testes atrelados a elementos removidos por requisito da missão: texto editorial ("The Food Service OS", "The Art of Operating", "Por trás de cada…") e botão de pausa (Vitest e Playwright) — trocados por asserções de ausência e de nova composição; teste de contraste dos tokens editoriais (removidos junto com os tokens); variante esperada do logo (`monoClaro` → `principal`). Total de testes Vitest permanece 124. Falhas encontradas durante a missão e corrigidas: deslocamento vertical de ~32 px da fotografia ao navegar entre login e recuperação em viewport curta (corrigido com alinhamento ao topo e altura mínima da fotografia); anel de foco duplicado no campo de senha (corrigido); teste da microinteração que expôs o uso da propriedade `translate` (ajustado).

## 12. Creative QA

Inspeção visual das capturas reais da aplicação em execução, comparadas ao mockup anexado.

1. A interface está visualmente mais limpa que a anterior? **Sim.** Sem painel dominante, geometria ou frase editorial; dois grupos sobre um único canvas.
2. Existe apenas um protagonista fotográfico? **Sim.** Uma fotografia; a pétala e a forma de fundo são acessórias.
3. Os elementos gráficos competem com a fotografia? **Não.** Uma pétala Terracota pequena e um círculo creme de baixo contraste. A pétala toca a foto e a margem inferior direita, como no mockup.
4. O formulário está integrado ao canvas? **Sim.** Sem cartão, sombra, moldura ou divisória; campos claros com borda de 1 px.
5. O logotipo oficial foi preservado? **Sim.** Arquivos originais (principal/negativo), sem filtro ou reconstrução; verificado em teste por variante.
6. A composição possui equilíbrio? **Sim** em 1440×900, 1366×768 e 1920×1080; foto e formulário têm pesos próximos e o grupo está centralizado.
7. Existe espaço negativo suficiente? **Sim**; em 1920×1080 o espaço é maior (margens/gap fluidos), sem desbalancear.
8. O resultado se aproxima do mockup? **Sim**, na estrutura, nas proporções, na posição da pétala, do logo, do controle de tema e da forma de fundo. Diferenças visíveis: a fotografia (outro prato, também editorial, mesma temperatura de cor) e a espessura/peso tipográfico do título (700 com tracking −0,04 em, conforme a missão). Comparação visual, não por métrica automática.
9. As animações são discretas? **Sim** por construção (opacidade/transform, ≈1 s, sem laços); não validadas quadro a quadro.
10. A interface parece um produto comercial premium? **Avaliação subjetiva:** a tela é sóbria e coerente com a identidade; a decisão final cabe à proprietária.

Correções feitas durante o QA: estabilidade do grupo funcional entre telas, anel de foco duplicado, asterisco de obrigatório (ausente no mockup), espaçamento entre palavras do título, tamanho do título abaixo de 360 px.

## 13. Capturas de tela

Diretório: `docs/engineering/evidence/BRASEA-ENG-002-R01/` (geradas por `apps/web/e2e/creative-qa.spec.ts`; sem credenciais).

| Obrigatória | Arquivo |
| --- | --- |
| Desktop light 1440×900 | `desktop-light-1440x900.png` |
| Desktop dark 1440×900 | `desktop-dark-1440x900.png` |
| Notebook 1366×768 | `notebook-light-1366x768.png` |
| Tablet 768×1024 | `tablet-portrait-light-768x1024.png` |
| Mobile light 390×844 | `mobile-light-390x844.png` |
| Mobile dark 390×844 | `mobile-dark-390x844.png` |
| Recuperação | `forgot-desktop-light-1440x900.png` (e `forgot-mobile-dark-390x844.png`, `forgot-unavailable-desktop-light-1440x900.png`) |
| Validação | `validation-desktop-light-1440x900.png` (e `validation-mobile-dark-390x844.png`) |
| Foco | `focus-desktop-light-1440x900.png` (e `focus-input-desktop-dark-1440x900.png`) |

Extras: 1920×1080, 1024×768, 430×932, 375×667 e 320×640.

## 14. Critérios de aceitação

| ID | Status | Evidência |
| --- | --- | --- |
| CA-001 Paleta oficial | PASS | Tokens gerados dos JSON oficiais (`tokens.test.ts`, `tokens:check`); capturas |
| CA-002 Logotipo oficial | PASS | e2e 2/2b (principal e negativo, imagem carregada); sem filtros |
| CA-003 Plus Jakarta Sans | PASS | Fonte Fontsource inalterada; capturas |
| CA-004 Identidade não descaracterizada | PASS | Inspeção visual (§12) |
| CA-005 Painel vermelho removido | PASS | Arquivos removidos; Vitest/e2e verificam ausência de painel/pausa |
| CA-006 Canvas contínuo | PASS | `AuthLayout`; capturas |
| CA-007 Composição fotográfica | PASS | Capturas desktop/mobile; teste de geometria |
| CA-008 Fotografia independente | PASS | Asset `.webp` independente integrado e verificado no build/e2e. Ressalva: autoria/licença a confirmar |
| CA-009 Excesso gráfico removido | PASS | Código e capturas |
| CA-010 Signature Petal | PASS | Teste da geometria; teste de uma única pétala; captura |
| CA-011 Forma de fundo discreta | PASS | Captura; `aria-hidden` testado |
| CA-012 Formulário sem card | PASS | Captura; marcação |
| CA-013 Espaço negativo | PASS | Inspeção visual |
| CA-014 Hierarquia refinada | PASS | Inspeção visual |
| CA-015 Próxima ao mockup | PASS | Comparação visual (§12-8); sem métrica automática |
| CA-016 Validação preservada | PASS | Vitest + e2e |
| CA-017 Alternância de senha | PASS | Vitest + e2e |
| CA-018 Recuperação preservada | PASS | Vitest + e2e |
| CA-019 Tema claro | PASS | e2e 7, capturas |
| CA-020 Tema escuro | PASS | e2e 7, axe dark, capturas |
| CA-021 Persistência de tema | PASS | e2e 8 e 8b |
| CA-022 Entrada implementada | PASS | Código; capturas após a sequência; tempos não medidos quadro a quadro |
| CA-023 Sem animações contínuas | PASS | e2e (nenhuma animação infinita) |
| CA-024 Microinterações | PASS | e2e (seta 0 → ≤ 3 px); estados de foco/hover/erro nas capturas |
| CA-025 Movimento reduzido | PASS | e2e (estado final imediato); regras `motion-reduce` |
| CA-026 Desktop | PASS | e2e 1920/1440/1366/1024 + capturas |
| CA-027 Tablet | PASS | e2e 768×1024 + captura |
| CA-028 Mobile | PASS | e2e 430/390/375/320 + capturas |
| CA-029 Sem rolagem horizontal | PASS | e2e (18 combinações) |
| CA-030 Teclado | PASS | e2e 11 e 11b |
| CA-031 Contraste | PASS | Testes de contraste dos tokens + axe (claro/escuro). Verificação automatizada parcial |
| CA-032 Typecheck | PASS | `pnpm typecheck` |
| CA-033 Lint | PASS | `pnpm lint` (+ `format:check`) |
| CA-034 Build | PASS | `pnpm build`, `pnpm build-storybook` |
| CA-035 Testes existentes | PASS | Vitest 124/124; Playwright 63/63 |
| CA-036 Regressões | PASS | §11 (corrigidas e registradas) |
| CA-037 Creative QA | PASS | §12 |
| CA-038 Capturas reais | PASS | §13 |
| CA-039 Engenharia preservada | PASS | §4 |
| CA-040 Sem autenticação falsa | PASS | Sem sessão/token/rota protegida; teste de privacidade |
| CA-041 Sem credencial exposta | PASS | e2e 15; varredura de segredos |
| CA-042 Documentação | PASS | `CURRENT_STATE.md`, `design-system-foundation.md`, `assets/photography/README.md`, este relatório |
| CA-043 Diff revisado | PASS | Diff revisado por commit antes do commit; sem arquivos inesperados (original PNG deixado fora do versionamento) |
| CA-044 Estado do Git | PASS | §15 |

## 15. Branch e commits

Branch: `refactor/authentication-gastronomic-signature` (base `feat/authentication-experience`). Sem push, merge ou deploy.

| Hash | Mensagem |
| --- | --- |
| `286bd16` | refactor(auth): redesign authentication composition |
| `05d6ace` | refactor(auth): refine typography and form surfaces |
| `f3e4a9f` | test(auth): validate redesigned authentication experience |
| (este commit) | docs(auth): document creative revision and evidence |

Observação: a composição e a integração da fotografia ficaram no mesmo commit por dependência de compilação (o layout importa os componentes de arte); a sequência de movimento está no commit de composição (`Reveal`, arte) e no de refinamento (atrasos de páginas/formulários).

## 16. Bloqueios

Nenhum bloqueio técnico. Dependência de governança: **autoria e licença da fotografia** (`Costela Braseada com Purê Cremoso.png`) precisam ser confirmadas pela proprietária; ela foi usada por ter sido colocada no repositório pela própria proprietária, mas a procedência não está registrada.

## 17. Limitações

- Teste manual com leitores de tela e outros navegadores (somente Chromium) não realizado; axe-core é verificação parcial.
- Comparação com o mockup é visual; não há regressão visual automatizada.
- O tamanho do título abaixo de 360 px (320 px) ainda quebra em duas linhas, de forma natural.
- Quando erros de validação aumentam a altura do formulário além da fotografia, o grupo é recentralizado verticalmente (pequeno deslocamento).
- Tokens derivados (borda de controle, foco, hover/active, desabilitado, alturas 54/56 px, coluna de 480 px) aguardam homologação.
- Bundle JS acima de 500 kB (sem code-splitting; inalterado).
- O PNG original (2,2 MB) não foi versionado; o WebP derivado foi.

## 18. Status final

**Concluída, com uma pendência de governança**: confirmação de autoria/licença da fotografia. Verificações automatizadas todas aprovadas; Creative QA e homologação visual final dependem da proprietária.
