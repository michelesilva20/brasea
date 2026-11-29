# Catálogo de assets da marca

Os arquivos originais permanecem em `assets/` (preservados byte a byte; mapeamento e SHA-256 em `docs/governance/package-import.json`). O pacote `@brasea/brand-assets` (`src/index.ts`) importa diretamente esses arquivos (logos, monogramas, favicon e ícones de app), sem copiá-los, movê-los, redesenhá-los ou converter PNG em SVG; nada foi movido para evitar quebrar referências. Status de aprovação: originais fornecidos pela proprietária nos kits v1.0 (tratados como APPROVED para uso; sem licença externa conhecida).

| Categoria | Local | Formatos | Observações |
|---|---|---|---|
| Logo principal / negativo / mono claro / mono escuro | `assets/brand/brasea-logo-*` | SVG + PNG | SVG é vetorização por contornos (ver `assets/brand/LEIA-ME.txt`) |
| Monograma (4 variantes) | `assets/brand/brasea-monograma-*` | SVG + PNG | — |
| Ícones de app / favicon | `assets/brand/brasea-app-icon.svg`, `brasea-icon-{32,180,192,512}.png`, `favicon.ico` | SVG, PNG, ICO | — |
| Bloom (claro, escuro, mono) | `assets/creative/svg/bloom*.svg` | SVG | Quatro pétalas |
| Grafismos | `assets/creative/svg/{curves,layers,rhythm,signals,tiles}.svg` | SVG | — |
| Tokens | `assets/creative/tokens/`, `assets/design-system/*.json` | JSON, CSS | Candidatos; não validados quanto a acessibilidade. Marca ≠ semântico: ver abaixo. |

## Tokens de marca e tokens semânticos

A paleta institucional não foi alterada. Os JSON oficiais dos kits permanecem intactos.

| Papel | Valor | Onde |
| --- | --- | --- |
| Marca — Carvão (institucional) | `#242321` | Paleta BRASEA; `--brand-charcoal` em `assets/creative/tokens/tokens.css` |
| Semântico — superfície escura | `#242321` | `assets/design-system/semantic.dark.json` → `surface` |
| Semântico — canvas escuro da aplicação | `#191817` | `assets/design-system/semantic.dark.json` → `canvas` |

`assets/creative/tokens/tokens.json` marca `dark.background` como `#242321` com status `proposed implementation tokens`. Isso é token de marca/proposta criativa, não o canvas semântico da aplicação. Na implementação futura de temas, usar canvas `#191817` e superfície `#242321`.

## Faltantes (não gerar substitutos)
Logo alternativo/horizontal distinto, versões transparentes explicitamente rotuladas, arquivos de fonte oficiais (a interface usa `@fontsource/poppins`, OFL-1.1, por instrução da proprietária em 29/11/2026; o kit oficial ainda registra Plus Jakarta Sans e os arquivos oficiais da marca seguem ausentes), ilustrações, fotografias, ícones de interface, motion assets, versões vetoriais nativas (originais de design).
