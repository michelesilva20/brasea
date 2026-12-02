# Pacotes compartilhados

Pacotes JavaScript do frontend (pnpm workspaces; pacotes TypeScript consumidos pelo código-fonte, sem etapa de build própria):

- `design-tokens` (`@brasea/design-tokens`): gerador de tokens a partir dos JSON oficiais (`pnpm tokens:generate` / `tokens:check`). Ver `docs/engineering/design-system-foundation.md`.
- `brand-assets` (`@brasea/brand-assets`): importa os logos e ícones oficiais de `assets/brand/` sem copiá-los nem alterá-los.
- `ui` (`@brasea/ui`): componentes, tema e Storybook (`pnpm storybook`).
- `api-client`: não criado (sem API nesta etapa).

Não compartilhar entidades Java entre serviços.

