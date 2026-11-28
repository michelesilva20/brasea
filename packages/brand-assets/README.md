# Catálogo de assets da marca

Os arquivos originais permanecem em `assets/` (preservados byte a byte; mapeamento e SHA-256 em `docs/governance/package-import.json`). Este diretório é o ponto de destino futuro do pacote `brand-assets`; nada foi movido para evitar quebrar referências. Status de aprovação: originais fornecidos pela proprietária nos kits v1.0 (tratados como APPROVED para uso; sem licença externa conhecida).

| Categoria | Local | Formatos | Observações |
|---|---|---|---|
| Logo principal / negativo / mono claro / mono escuro | `assets/brand/brasea-logo-*` | SVG + PNG | SVG é vetorização por contornos (ver `assets/brand/LEIA-ME.txt`) |
| Monograma (4 variantes) | `assets/brand/brasea-monograma-*` | SVG + PNG | — |
| Ícones de app / favicon | `assets/brand/brasea-app-icon.svg`, `brasea-icon-{32,180,192,512}.png`, `favicon.ico` | SVG, PNG, ICO | — |
| Bloom (claro, escuro, mono) | `assets/creative/svg/bloom*.svg` | SVG | Quatro pétalas |
| Grafismos | `assets/creative/svg/{curves,layers,rhythm,signals,tiles}.svg` | SVG | — |
| Tokens | `assets/creative/tokens/`, `assets/design-system/*.json` | JSON, CSS | Candidatos; não validados quanto a acessibilidade |

## Faltantes (não gerar substitutos)
Logo alternativo/horizontal distinto, versões transparentes explicitamente rotuladas, fontes (Plus Jakarta Sans não está no repositório; confirmar licença OFL antes de incluir), ilustrações, fotografias, ícones de interface, motion assets, versões vetoriais nativas (originais de design).
