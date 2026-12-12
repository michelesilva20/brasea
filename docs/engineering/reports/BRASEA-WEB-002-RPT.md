# BRASEA-WEB-002 · Before the Service

Implementação local na branch `feat/brasea-web-002-authentication-experience`, com os commits `710abff` e `222dc13`. A entrada da plataforma está em `http://localhost:5173/login` no ambiente padrão.

## Direção visual e integração

- Entrada React com a composição Before the Service, assinatura institucional, fotografia aprovada e grafismos oficiais. O painel funcional vem primeiro no celular. O tema React usa a preferência existente claro, escuro ou sistema.
- A ação Entrar na BRASEA inicia o fluxo OIDC já existente no Gateway. O formulário de credenciais pertence ao Keycloak e mantém os controles nativos de senha e as rotas de recuperação. O tema do provedor acompanha a preferência do sistema na origem do Keycloak. A escolha manual do React fica na origem da aplicação.
- O tema do Keycloak recebe cópias em bytes do logotipo negativo, do grafismo Bloom e da fotografia aprovados porque o provedor serve seus próprios recursos. A origem e a licença do arquivo original da fotografia continuam pendentes de comprovação, conforme [inventário de fotografia](../../../assets/photography/README.md).
- O frontend ERP e o tema do provedor declaram `noindex`. A sessão, PKCE, CSRF, callback e logout continuam sob o Gateway. O escopo de implementação é apresentação e feedback de transição.
- O estudo consultou a composição editorial da Profitize e os mecanismos de customização de tema do Keycloak. A busca editorial do Dribbble não respondeu. [Profitize](https://profitize.com.br/) · [Keycloak](https://www.keycloak.org/ui-customization/themes)

## Evidências

- Entrada [desktop claro](../evidence/BRASEA-WEB-002/entrada-light-1440.png), [desktop escuro](../evidence/BRASEA-WEB-002/entrada-dark-1440.png), [mobile claro](../evidence/BRASEA-WEB-002/entrada-light-390.png) e [mobile escuro](../evidence/BRASEA-WEB-002/entrada-dark-390.png).
- Keycloak [desktop claro](../evidence/BRASEA-WEB-002/keycloak-light-1440.png), [desktop escuro](../evidence/BRASEA-WEB-002/keycloak-dark-1440.png), [mobile claro](../evidence/BRASEA-WEB-002/keycloak-light-390.png) e [mobile escuro](../evidence/BRASEA-WEB-002/keycloak-dark-390.png).
- `scripts/verify-auth-login.ps1` confirmou login, sessão, validação no Identity e logout. Chromium confirmou mostrar e ocultar senha, erro genérico com credenciais sintéticas inválidas, abertura da recuperação e `noindex` no provedor.
- Entrada validada em oito larguras de 360 a 1920 px, nos temas claro e escuro. Axe não detectou violações A/AA na entrada nas duas larguras capturadas e nos dois temas. A verificação da fundação retornou `REQUIRED: PASS`. A verificação de tokens também passou.
- `auth.spec.ts` teve 41/43 na primeira rodada. O teste da marca foi atualizado para exigir a assinatura institucional prevista e passou isoladamente. A recuperação em 768 × 1024 ultrapassou o limite ao abrir a página na rodada paralela e passou na repetição isolada.
- No build final, os quatro testes de composição, marca e recuperação selecionados no Playwright passaram. No Vitest, as quatro suítes da feature passaram. Na suíte de integração da aplicação, 11 casos passaram em conjunto e o caso de contexto empresarial, que encontrou o Workspace carregando naquela rodada, passou separadamente.
- O build de produção, o lint e o TypeScript passaram. A fotografia original tem 137 kB. O build emite seu preload nas rotas de acesso e reserva o espaço do conteúdo enquanto a rota carrega.
- Lighthouse 13.8.0, com Chrome headless e build de produção local, em uma passagem por perfil após o ajuste. Mobile obteve 68/100 em performance, LCP de 2,90 s e CLS de 0,008. Desktop obteve 77/100, LCP de 0,72 s e CLS abaixo de 0,001. Ambos obtiveram 100/100 em acessibilidade e 96/100 em boas práticas. A rodada anterior obteve 52 (mobile) e 69 (desktop) em performance. A meta 95 segue aberta. Os relatórios estão em `test-results/auth-web-002-lighthouse`. São medições da entrada, sem dados de campo nem tempo do provedor.
