# BRASEA — UX Blueprint v1.0
FSOS-UX-001 | Revisão 0 | 28/11/2026 | Status: aguardando homologação

Objetivo: consolidar a arquitetura de experiência do Food Service OS para orientar design, engenharia e demonstração. Escopo: MVP Management, POS, Kitchen e Intelligence. Fonte: decisões e estudos da conversa; não constitui revisão independente do PRD original.


# 01 / Registro de decisões
| ID | Decisão homologada |
| --- | --- |
| DEC-035 | Intelligent Workspace |
| DEC-036 | Contextual Hybrid RBAC |
| DEC-037 | Adaptive Navigation Shell |
| DEC-038 | Intelligent Workflow Experience |
| DEC-039 | Reservation & Consumption |
| DEC-040 | Adaptive Information Density |
| DEC-041 | Omnipresent Intelligence |
| DEC-042 | Adaptive Intelligence Partner |

## Dependências criativas
Creative Bible v1.0 (DEC-034): Plus Jakarta Sans, paleta Original, Bloom, Adaptive Editorial, Mixed Media Editorial, Kinetic Geometry e Hybrid Iconography. Preservar o Brand Kit; não reconstruir o logotipo com fonte.


## Limites
Sem pagamentos reais, emissão fiscal, aplicativo móvel nativo, quiosque, billing ou gestão avançada de franquias no MVP. A IA não é requisito para a operação essencial. Stack técnica ainda não homologada.


# 02 / Arquitetura e usuários
Autenticação → seleção de organização/unidade → Intelligent Workspace → aplicação autorizada. Contexto e sessão compartilhados; mudança de unidade revalida acesso. Bloom transversal e dedicado.

| Perfil fictício | Experiência prioritária | Escopo inicial proposto |
| --- | --- | --- |
| Helena / proprietária | Management, Bloom | Gestão, indicadores e administração |
| Rafael / gerente | Management, POS, Kitchen | Operação de unidades autorizadas |
| Clara / atendente | POS | Pedidos e disponibilidade |
| Miguel / cozinha | Kitchen | Fila, preparo e consulta autorizada |
RBAC contextual: validar identidade, permissão, organização e unidade no servidor. Negar por padrão; personalização nunca concede acesso. Perfis customizados, delegação temporária e políticas avançadas ficam para evolução.


## Jornada Forno 27 (cenário fictício)
| Momento | Experiência |
| --- | --- |
| 09h–10h | Proprietária planeja; gerente confere estoque. |
| 16h30 | Cozinha consulta produção e fichas autorizadas. |
| 18h–19h30 | Atendente registra pedidos; cozinha prepara. |
| 20h15 | Gerente revisa recomendação de reposição. |
| 23h–23h30 | Gerente confere operação; proprietária analisa resultados. |

## Navegação
Management: desktop com menu lateral. POS: catálogo e carrinho touch-first. Kitchen: fila de alto contraste. Bloom: conversas, evidências e aprovações. Preservar rascunhos, contexto e localização previsível dos comandos.


# 03 / Fluxos e critérios de aceitação
| Fluxo | Resultado esperado |
| --- | --- |
| UF-001 Order to Kitchen | Pedido confirmado, encaminhado, preparado, entregue e encerrado. |
| UF-002 Inventory to Availability | Reserva atômica na confirmação; consumo ao iniciar preparo. |
| UF-003 Data to Intelligence | Eventos autorizados alimentam análise, previsão e insights. |
| UF-004 Insight to Action | Recomendação fundamentada; proposta revisada por pessoa autorizada. |
Estados candidatos: DRAFT → CONFIRMED → QUEUED → IN_PREPARATION → READY → DELIVERED → COMPLETED; CANCELLED como alternativa. Separação de estados comerciais e de produção deverá ser validada na arquitetura técnica.


## Aceitação inicial (proposta)
CA-001  Bloquear reservas acima do disponível.

CA-002  Reservar todos os ingredientes ou rejeitar a confirmação integralmente.

CA-003  Liberar reserva ao cancelar antes do preparo.

CA-004  Impedir consumo duplicado por item.

CA-005  Não devolver automaticamente insumo consumido.

CA-006  Registrar movimentações rastreáveis.

CA-007  Isolar organização e unidade.

CA-008  Manter fluxo operacional sem IA.

CA-009  Preservar consistência em pedidos concorrentes.

CA-010  Exigir autorização para ajustes manuais.


# 04 / Inventário de interfaces
52 experiências candidatas; IDs mantidos conforme inventário da conversa. Uma experiência pode ser página, modal ou painel, não necessariamente uma rota.


## IAM / 5
IAM-001 Login · IAM-002 Recuperação de senha · IAM-003 Redefinição de senha · IAM-004 Seleção de organização e unidade · IAM-005 Meu perfil e preferências


## WKS / 3
WKS-001 Workspace Hub · WKS-002 Central de notificações · WKS-003 Seletor de aplicações


## MGT / 19
MGT-001 Dashboard operacional · MGT-002 Listagem de ingredientes · MGT-003 Cadastro e edição de ingrediente · MGT-004 Detalhes do ingrediente · MGT-005 Posição de estoque · MGT-006 Movimentações de estoque · MGT-007 Registro de movimentação · MGT-008 Listagem de fichas técnicas · MGT-009 Editor de ficha técnica · MGT-010 Categorias do cardápio · MGT-011 Listagem de produtos · MGT-012 Cadastro e edição de produto · MGT-013 Listagem de pedidos · MGT-014 Detalhes do pedido · MGT-015 Configuração da organização · MGT-016 Gestão de unidades · MGT-017 Gestão de usuários · MGT-018 Perfis e permissões · MGT-019 Auditoria operacional


# 05 / Inventário (continuação)

## POS / 8
POS-001 Central de atendimento · POS-002 Catálogo de produtos · POS-003 Personalização de item · POS-004 Carrinho e resumo do pedido · POS-005 Confirmação de pedido · POS-006 Pedidos ativos · POS-007 Detalhes do pedido · POS-008 Histórico de atendimento


## KDS / 3
KDS-001 Kitchen Display System · KDS-002 Detalhes de produção · KDS-003 Histórico de produção


## BLM / 9
BLM-001 Bloom Home · BLM-002 Interface conversacional · BLM-003 Histórico de conversas · BLM-004 Central de insights · BLM-005 Detalhes do insight · BLM-006 Previsões de demanda · BLM-007 Recomendações de reposição · BLM-008 Central de aprovações · BLM-009 Revisão de ação proposta


## SHR / 5
SHR-001 Acesso negado · SHR-002 Página não encontrada · SHR-003 Sessão expirada · SHR-004 Indisponibilidade temporária · SHR-005 Seletor de contexto


## Padrões de composição
| Padrão | Aplicação |
| --- | --- |
| Overview Canvas | Dashboard e indicadores |
| Data Workspace | Estoque, auditoria, listagens |
| Structured Editor | Cadastros e fichas técnicas |
| Contextual Detail | Detalhe em contexto |
| Touch-first / Focus-first | POS e Kitchen |
| Conversacional | Bloom Space e Assist |

# 06 / Bloom e passagem para design
Omnipresent Intelligence: Space (ambiente dedicado), Assist (painel contextual), Signals (insights incorporados). Mesma camada de inteligência; não três agentes independentes. Nomes de superfícies são propostas de organização.


## Contrato de comunicação
Adaptar nível de detalhe à função, sem modificar fatos ou conceder acesso. Ser claro, profissional, humano e orientado a evidências. Distinguir fato, estimativa e recomendação. Exibir origem, atualização, limites e impacto quando aplicável. Admitir insuficiência de dados.

| Autonomia MVP | Limite |
| --- | --- |
| L0–L1 | Observar, analisar e explicar dados autorizados. |
| L2 | Recomendar, sem executar. |
| L3 | Preparar proposta para revisão humana; nenhuma compra automática. |

## Exemplo de resposta
Gerente: “Disponível: 3,8 kg. Reposição sugerida: 4 kg. Posso preparar uma proposta para revisão.” Evidências fictícias: demanda 6,5 kg + segurança 1 kg − disponível 3,8 kg = necessidade 3,7 kg, arredondada para 4 kg.


## Pendências e gate de homologação
Validar inventário contra PRD; detalhar wireframes das 52 experiências, matriz de permissões e estados de pedido; definir exceções, recuperação de falhas, estados vazios, acessibilidade e critérios por tela. Especificar a integração técnica e testes em fase posterior. Não há software implementado nesta etapa.

Para Fase 06: priorizar o ciclo demonstrável de pedido, cozinha, estoque e Bloom; criar componentes e tokens sem modificar a identidade homologada. A sequência de entrega é proposta, não aprovação de ampliação de escopo.
