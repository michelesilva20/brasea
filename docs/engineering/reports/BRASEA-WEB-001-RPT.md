# BRASEA-WEB-001 · The Connected Table

Implementação local em 12/12/2026. Branch `feat/brasea-web-001-landing-page`, a partir de `52491ed`. A versão pública é a saída estática de `apps/landing`. Os comandos e a procedência das imagens estão no [README da landing](../../../apps/landing/README.md).

## Direção e fontes

- O briefing BRASEA-WEB-001 definiu as dez cenas, a progressão do prato para a operação e a descoberta do ecossistema como objetivo atual. O HTML do Design System foi usado como referência visual. Tokens, Poppins, logo, monograma e grafismos vieram do monorepo.
- A composição usa fotografia quente, tipografia em grande escala, ilustrações de comandas, linhas que ligam os ambientes e alternância entre superfícies claras e cinematográficas. O estudo considerou cadência editorial gastronômica e maneiras de apresentar interfaces. As referências Awwwards e Pinterest ficaram inacessíveis pelo navegador de pesquisa. [La Aurora Cantina](https://www.magnatedesigns.com/projects/la-aurora-cantina), [Trilha](https://profitize.com.br/build/landing-pages/trilha), [Margem](https://profitize.com.br/build/landing-pages/margem), [Kavro](https://dribbble.com/shots/27685350-Kavro-Restaurant-Management-SaaS-Landing-Page), [SAVORO](https://dribbble.com/shots/27634467--SAVORO-Restaurant-Menu-Management)
- A documentação de contexto ainda registra Product Bible, PRD e DEC-064 como pendências. A copy tomou como base o código da branch, `CURRENT_STATE.md`, `ROADMAP.md`, as Bíblias recuperadas e os relatórios ENG-005 e ENG-010–016.

## Estágio das experiências apresentadas

| Experiência | Estágio apresentado |
| --- | --- |
| Identidade, organizações, unidades e permissões | Implementadas em desenvolvimento local. |
| Management, produtos, categorias, ingredientes e estoque | Implementados em desenvolvimento local. A vitrine usa dados fictícios. Os indicadores da Visão geral são ilustrativos. |
| POS, Kitchen e jornada do Forno 27 | Visão de produto. O percurso ilustrado conecta atendimento, estoque, preparo, entrega e indicadores. |
| Bloom AI | Visão de produto. O exemplo explicita evidências, limites e revisão humana. |
| Segmentos gastronômicos | Público da proposta, ilustrado por composições editoriais originais. |

## Decisões técnicas

- `apps/landing` é o aplicativo público independente definido na estrutura-alvo do monorepo. React é pré-renderizado no build e hidratado no navegador. O conteúdo inicial inclui FAQ, títulos, copy, Open Graph e JSON-LD com EMILABS, BRASEA, site e página.
- As animações combinam CSS, SVG e observação de entrada no viewport. A ampliação por rolagem e a fixação do contexto da comanda são limitadas a desktop com movimento permitido. Tema, menu, abas, galeria e divulgações são operáveis por teclado.
- Canonical, URL social absoluta e sitemap são gerados com a origem oficial informada ao build. O ambiente local usa `noindex`. A geração de FAQ enriquecido foi dispensada. [Guia SEO](https://developers.google.com/search/docs/fundamentals/seo-starter-guide), [Guia de busca generativa](https://developers.google.com/search/docs/fundamentals/ai-optimization-guide)
- O objetivo dos CTAs é explorar o Management e o Ecossistema. Eventos locais registram interações para futura integração, sem serviço coletor.

## Verificações

- Implementação em `e7277ac`. Build, TypeScript, lint e formatação da landing passaram. Playwright em Chromium passou 13/13. A verificação da fundação retornou `REQUIRED: PASS`.
- Lighthouse 13.8.0 executado no build local. Os quatro relatórios completos estão em `test-results/landing-lighthouse`. O teste local rodou com `noindex` e houve carga de outros testes. A meta de performance 95 não foi atingida nas primeiras medições. A saída com origem HTTPS de teste confirmou canonical e sitemap.
- O Vitest do monorepo registrou 215/227, com falhas em suítes do ERP durante a execução paralela. O pacote da landing passou sua suíte própria.
- Capturas de [desktop claro](../evidence/BRASEA-WEB-001/desktop-light.webp), [desktop escuro](../evidence/BRASEA-WEB-001/desktop-dark.webp), [mobile claro](../evidence/BRASEA-WEB-001/mobile-light.webp), [mobile escuro](../evidence/BRASEA-WEB-001/mobile-dark.webp) e [página completa](../evidence/BRASEA-WEB-001/landing-completa.webp).

## Pendências de publicação

Confirmar domínio e páginas legais, decidir o destino comercial e integrar analytics somente com configuração aprovada. Os testes automatizados cobrem Chromium e axe. A revisão em Safari, dispositivos físicos e leitores de tela segue pendente. Não houve publicação.
