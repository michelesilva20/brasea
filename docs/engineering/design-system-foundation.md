# Design System — fundação (BRASEA-ENG-002 / ENG-002-R01)

Implementação inicial dos tokens e componentes usados pela experiência de autenticação. Fontes oficiais: `assets/design-system/*.json` e `assets/creative/tokens/tokens.json` (nunca editados). Marca e semântica não se confundem: Carvão `#242321` é cor institucional e superfície escura; `#191817` é o canvas escuro semântico.

## Pipeline de tokens

```
assets/design-system/*.json  ─┐
assets/creative/tokens/*.json ┴─> packages/design-tokens/scripts/generate.ts
                                   ├─> src/tokens.css          (variáveis --brasea-*)
                                   └─> src/tokens.generated.ts (valores tipados)
```

- Gerar: `pnpm tokens:generate`. Verificar defasagem: `pnpm tokens:check` (também coberto por teste Vitest).
- Os dois arquivos gerados são versionados; não editar à mão.

## Três camadas

| Camada | Exemplos | Observação |
| --- | --- | --- |
| Primitive | `--brasea-color-brasa/terracota/creme/carvao`, espaçamento 4–96, raios, escala tipográfica, durações e easings, z-index | Independente de tema |
| Semantic | `--brasea-color-canvas/surface/surface-elevated/border/border-control/text-primary/text-secondary/primary/on-primary/focus/success/warning/danger/info` | Claro em `:root, [data-theme="light"]`; escuro em `[data-theme="dark"]` (e `prefers-color-scheme` quando não há `data-theme`) |
| Component | `--brasea-button-height-md/lg`, `--brasea-input-height`, `--brasea-icon-button-size`, `--brasea-form-max-width` | Independente de tema |

O Tailwind CSS v4 consome as variáveis por `@theme inline` em `packages/ui/src/theme.css` (`bg-canvas`, `text-fg`, `border-line-control`, `rounded-controls` …). Não há cores soltas em componentes.

## Tokens DERIVADOS — pendentes de homologação da proprietária

Não existem nos JSON oficiais; foram derivados nesta missão para atender WCAG 2.2 AA e o estado interativo. **Aguardam aprovação.**

| Token | Claro | Escuro | Motivo |
| --- | --- | --- | --- |
| `border-control` | `#8C7B68` | `#8A8176` | Contraste não textual ≥ 3:1 da borda de campos (WCAG 1.4.11) |
| `focus` | = `primary` (`#A92E23`) | = `primary` (`#E46C42`) | Anel de foco com ≥ 3:1 |
| `primary-hover` / `primary-active` | mistura 88% / 78% com Carvão | mistura 88% / 78% com Creme | Estados do botão primário |
| `disabled-bg` / `disabled-text` | `border` / `text-secondary` | idem | Estado desabilitado |
| `--brasea-button-height-lg`, `--brasea-input-height` | 54 px / 56 px | 54 px / 56 px | ENG-002-R01 (botão 54 px; campos 54–58 px) |
| `--brasea-form-max-width` | 480 px | 480 px | ENG-002-R01 (coluna do formulário) |

## Tipografia

Poppins via `@fontsource/poppins` (pesos 400–800, latim, OFL-1.1), por instrução da proprietária em 29/11/2026. Empacotada localmente (sem CDN). A Poppins não tem corte variável publicado; cada peso é um arquivo. O kit oficial ainda registra Plus Jakarta Sans e não foi alterado; os arquivos de fonte oficiais da marca continuam ausentes.

## Tema

- Modos `light`, `dark` e `system` (padrão). Persistência exclusiva da preferência em `localStorage['brasea.theme']`.
- `apps/web/index.html` aplica `data-theme` antes da primeira pintura (sem flash); `ThemeProvider` assume depois. Transição de cor de 250 ms, desativada em `prefers-reduced-motion`.

## Componentes (`packages/ui`)

Button (primary, secondary, outline, ghost, destructive; default/hover/focus-visible/active/disabled/loading), IconButton, Input, PasswordInput, FormField, Checkbox, Typography (`Heading`, `Text`), Logo, ThemeToggle, Spinner, Alert (info/success/warning/error). Storybook: `pnpm storybook` (porta 6006).

Acessibilidade embutida: label associada, `aria-describedby`/`aria-invalid`, região `aria-live="polite"` para erros, erro com ícone e texto (não só cor), alvos ≥ 44 px, foco visível, `loading` com `aria-busy`/`aria-disabled` sem alterar o layout.

## Logo

`selectLogoVariant(contexto, tema)`: canvas claro → principal; canvas escuro → negativo (usado na autenticação, acima do formulário). O contexto `editorial` (mono claro/negativo sobre superfície de marca) permanece na API, sem uso na autenticação após a R01. Arquivos originais de `assets/brand/` importados sem alteração; nenhum redesenho nem conversão de PNG para SVG.

## Direção criativa da autenticação — Gastronomic Signature (ENG-002-R01)

"Gastronomic Gallery + Signature Minimalism": canvas contínuo (`#FAF7F1` claro / `#191817` escuro), sem cartões nem divisórias; grupo esquerdo = fotografia vertical + uma Signature Petal; grupo direito = logo oficial + formulário funcional. Substitui a composição Kinetic Geometry (painel vermelho, Bloom central, círculos, linhas, pausa), rejeitada visualmente.

- **Fotografia**: asset independente `assets/photography/authentication-gastronomic-editorial.webp` (ver `assets/photography/README.md`). Enquanto ausente, `GastronomicImage` exibe placeholder identificado como pendência; ao adicionar o arquivo, ele é detectado em tempo de build (`import.meta.glob`).
- **Signature Petal**: uma pétala do Bloom oficial (`assets/creative/svg/bloom.svg`, rotação 90°), Terracota, decorativa; `geometry.ts` é conferido contra o SVG por teste.
- **Forma de fundo**: círculo suave Creme/elevado no canto superior esquerdo, decorativo.
- **Motion**: entrada única de ~1 s (foto, pétala, logo, título, campos e botão em sequência, só opacidade/transform); sem laços contínuos, parallax ou rotação; `prefers-reduced-motion` remove a coreografia; troca de tema 250 ms.
- **Tipografia**: título fluido 42–48 px (`Heading size="title"`), overline 12 px/0,22 em, `Text variant="lead"` 17–19 px, `small` 13 px.
## Limites conhecidos

- WCAG 2.2 AA é meta; esta fundação não declara conformidade. Verificações: cálculo local de contraste dos tokens, axe-core automatizado e testes de teclado. Falta teste manual com leitores de tela.
- Os tokens derivados acima dependem de homologação.
- Fonte oficial da marca (arquivos) ausente; usada a variante OFL do Fontsource.
