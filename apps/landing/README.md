# BRASEA · The Connected Table

Landing institucional independente do ERP. O site apresenta o Management em desenvolvimento local e a visão de produto para POS, Kitchen e Bloom AI.

## Executar

Com Node 24 e pnpm 9.15.4, na raiz do monorepo:

```powershell
pnpm install --frozen-lockfile
pnpm --filter @brasea/landing dev
```

Desenvolvimento em [localhost:5180](http://localhost:5180/). Para conferir a saída estática, os metadados e o comportamento no carregamento:

```powershell
pnpm --filter @brasea/landing build
pnpm --filter @brasea/landing preview
```

O build gera `apps/landing/dist` e a prévia roda em [localhost:4180](http://localhost:4180/).

## Arquitetura

React e Vite geram HTML estático e hidratam somente no navegador. A composição usa o CSS dos tokens compartilhados, a Poppins local, o pacote oficial de marca e grafismos do Creative Kit. A interação usa controles nativos onde cabem, CSS para movimento e um observador de visibilidade para iniciar animações locais.

O HTML local é gerado com `noindex` e sem canonical. Quando houver domínio homologado, o build pode receber a variável `BRASEA_LANDING_ORIGIN` com a origem HTTPS oficial para gerar canonical, Open Graph absoluto, robots.txt e sitemap. O site público é servido pela pasta `dist` de forma independente.

O tema grava somente uma preferência visual no navegador. Os CTAs e controles interativos emitem o evento local `brasea:landing`, com campos `action` e `target`, para futura integração de analytics. Atualmente o site não envia eventos, não coleta leads e não acessa APIs do ERP.

## Validação

```powershell
pnpm typecheck
pnpm exec eslint apps/landing
pnpm exec prettier --check apps/landing
pnpm --filter @brasea/landing build
pnpm exec playwright install chromium
pnpm --filter @brasea/landing test:e2e
```

O Playwright usa o build de produção, verifica o HTML inicial sem JavaScript, links, metadados, interações, oito larguras e acessibilidade com axe. Capturas são salvas em `test-results/landing`.

## Origem das imagens

- Logos, monograma e grafismos Bloom e Layers vêm dos kits BRASEA no monorepo.
- Hero e sete imagens de segmentos são composições geradas para esta campanha com OpenAI ImageGen, exportadas em WebP. Elas ilustram os segmentos e não representam clientes.
- A Visão geral vem da evidência demonstrativa ENG-005. Produtos e Ingredientes vêm dos ensaios com dados sintéticos ENG-014 e ENG-015. O quadro de Estoque é uma reconstrução editorial do fluxo local com dados fictícios.

Veja o [relatório BRASEA-WEB-001](../../docs/engineering/reports/BRASEA-WEB-001-RPT.md).
