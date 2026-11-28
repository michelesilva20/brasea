# BRASEA

Food Service Operating System AI-native · The Modern Table.

Fundação de engenharia para desenvolvimento. Leia [AGENTS.md](AGENTS.md), [PROJECT_CONTEXT.md](PROJECT_CONTEXT.md), [CURRENT_STATE.md](CURRENT_STATE.md) e [ROADMAP.md](ROADMAP.md).

| Diretório | Responsabilidade |
| --- | --- |
| services/identity | Organizações, vínculos e permissões contextuais |
| services/operations | Pedidos, catálogo, receitas e estoque |
| services/production | Comandas e produção |
| services/analytics | Projeções e indicadores |
| services/bloom | Inteligência governada |
| services/gateway-bff | BFF e fronteira OIDC |
| apps/ | Experiências frontend a implementar |
| packages/ | Pacotes JS compartilhados a implementar |
| docs/ | Referências, governança e ambiente |
| assets/ | Kits originais aguardando incorporação |
| infra/ | Instruções de infraestrutura; nenhum provisionamento |
| scripts/ | Verificação e build local |

Java 25; Maven 3.6.3+; Node e pnpm. Cada serviço tem build independente. Consulte [ambiente](docs/development.md). A fundação não implementa fluxos de negócio ou integração com infraestrutura. Segredos ficam fora do Git.

