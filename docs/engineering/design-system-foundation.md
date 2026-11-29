# Design System — fundação (BRASEA-ENG-002)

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
| Semantic | `--brasea-color-canvas/surface/surface-elevated/border/border-control/text-primary/text-secondary/primary/on-primary/focus/success/warning/danger/info`; `--brasea-editorial-*` | Claro em `:root, [data-theme="light"]`; escuro em `[data-theme="dark"]` (e `prefers-color-scheme` quando não há `data-theme`) |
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
| `--brasea-editorial-*` | Brasa sobre Creme/Terracota/Carvão | Carvão sobre Creme/Terracota/Brasa | Composição do painel editorial |
| `--brasea-button-height-lg`, `--brasea-input-height` | 52 px | 52 px | Especificação da missão (controles de 52 px) |
| `--brasea-form-max-width` | 400 px | 400 px | Especificação da missão |

## Tipografia

Plus Jakarta Sans (variável) via `@fontsource-variable/plus-jakarta-sans` 5.3.0, licença OFL-1.1 conforme `package.json` do pacote. A fonte é empacotada localmente (sem CDN). Os arquivos de fonte oficiais da marca continuam ausentes do repositório (lacuna registrada).

## Tema

- Modos `light`, `dark` e `system` (padrão). Persistência exclusiva da preferência em `localStorage['brasea.theme']`.
- `apps/web/index.html` aplica `data-theme` antes da primeira pintura (sem flash); `ThemeProvider` assume depois. Transição de cor de 250 ms, desativada em `prefers-reduced-motion`.

## Componentes (`packages/ui`)

Button (primary, secondary, outline, ghost, destructive; default/hover/focus-visible/active/disabled/loading), IconButton, Input, PasswordInput, FormField, Checkbox, Typography (`Heading`, `Text`), Logo, ThemeToggle, Spinner, Alert (info/success/warning/error). Storybook: `pnpm storybook` (porta 6006).

Acessibilidade embutida: label associada, `aria-describedby`/`aria-invalid`, região `aria-live="polite"` para erros, erro com ícone e texto (não só cor), alvos ≥ 44 px, foco visível, `loading` com `aria-busy`/`aria-disabled` sem alterar o layout.

## Logo

`selectLogoVariant(contexto, tema)`: editorial claro → mono claro; editorial escuro → negativo; canvas claro → principal; canvas escuro → negativo. Arquivos originais de `assets/brand/` importados sem alteração; nenhum redesenho nem conversão de PNG para SVG.

## Motion — Kinetic Geometry

Geometria oficial dos SVGs (`assets/creative/svg/`) reorganizada em componentes React (`geometry.ts`, conferida contra os SVGs por teste). Entrada e transições de rota com Motion (opacidade/deslocamento, 250–700 ms); laços contínuos em CSS, pausáveis pelo botão "Pausar animação" e desativados em `prefers-reduced-motion`. Sem WebGL.

## Limites conhecidos

- WCAG 2.2 AA é meta; esta fundação não declara conformidade. Verificações: cálculo local de contraste dos tokens, axe-core automatizado e testes de teclado. Falta teste manual com leitores de tela.
- Os tokens derivados acima dependem de homologação.
- Fonte oficial da marca (arquivos) ausente; usada a variante OFL do Fontsource.
