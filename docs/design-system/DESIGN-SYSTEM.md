# BRASEA — Design System Bible v1.0
FSOS-DS-001 | Revisão 0 | 28/11/2026 | Aguardando homologação

## 01 / Decisões e identidade

DEC-044 — Signature Editorial: composição autoral, tipografia precisa e grafismos orgânicos.

DEC-045 — Signature Surfaces: superfícies funcionais e blocos editoriais seletivos.

DEC-046 — Intelligent Command Canvas: indicadores, atividade e Bloom no Management.

DEC-047 — Adaptive Commerce Canvas: catálogo visual ou compacto, carrinho preservado.

DEC-048 — Adaptive Production Canvas: quadro e comandas de produção.

DEC-049 — Living Intelligence Canvas: conversação, dados, evidências e revisão humana.

DEC-050 — Signature Hybrid: primitivas acessíveis, biblioteca compartilhada e componentes proprietários.

Preservar Brand Bible, Creative Bible e UX Blueprint homologado (DEC-043). Não redesenhar a marca. Plus Jakarta Sans; paleta Brasa #A92E23, Terracota #E46C42, Creme #F6E9D3 e Carvão #242321. Hybrid Iconography, Mixed Media Editorial e Kinetic Geometry. Expressão Immersive na comunicação, Balanced na gestão e Bloom, Functional no POS e Kitchen.

## 02 / Fundamentos e tokens

Arquitetura: primitivos → semânticos por tema → componentes. Não espalhar valores literais no código. Os JSON anexos são candidatos técnicos, não uma biblioteca implementada.

Espaçamento: 4, 8, 12, 16, 20, 24, 32, 40, 48, 64, 80, 96 px. Raios: 4, 8, 12, 16, 24 px e circular. Tipografia proposta: display 54, H1 36, H2 28, H3 22, corpo 16, legenda 12 px.

Light: canvas #FAF7F1, superfície #FFFFFF, texto #242321, ação #A92E23. Dark: canvas #191817, superfície #242321, elevado #302E2B, texto #F6E9D3, ação #E46C42 com texto #242321.

Cores semânticas distintas de marca: sucesso, alerta, erro e informação. Usar texto e ícone além da cor. Validar contraste de cada combinação, foco, bordas de controles e estados interativos.

Motion: assemble, rotate, expand, reveal, transform. Proposta: 120 ms para feedback, 200 ms para transição curta e 320 ms para painel; respeitar preferência por movimento reduzido. Animações do Bloom devem refletir estado real.

## 03 / Biblioteca de componentes

Actions: Button, Icon Button, Button Group, Split Button.

Forms: Input, Textarea, Select, Combobox, Checkbox, Radio, Switch, Date Picker, Quantity Input, Search Input.

Data Display: Data Table, Pagination, Metric Card, Status Indicator, Avatar, Tooltip, Progress, Chart Container.

Navigation: App Rail, Sidebar, Breadcrumb, Tabs, Context Selector, Navigation Drawer.

Feedback: Alert, Toast, Skeleton, Empty State, Error State, Loading Indicator.

Overlays: Modal, Drawer, Popover, Dropdown Menu, Confirmation Dialog.

Bloom: Bloom Avatar, Bloom Message, Insight Card, Evidence Panel, Recommendation Card, Approval Card, Prediction Card.

Operations: Product Card, Cart Item, Order Ticket, Kitchen Column, Stock Indicator, Recipe Editor, Order Timeline.

Assinaturas adicionais: Signature Metric, Bloom Surface, Stock Pulse, Operational Ticket, Production Timer, Priority Signal, Station Identity e Production Action. Reutilizar equivalentes quando possível.

Contrato mínimo: finalidade, variantes, estados, propriedades, eventos, teclado, foco, semântica, tema, responsividade e testes. Botões não devem confirmar sucesso antes do servidor; formulários preservam dados após falhas.

## 04 / Aplicações e composição

Workspace: launcher por permissão, contexto de organização e unidade, continuidade. Management: Overview Canvas, Data Workspace, Structured Editor e Contextual Detail. Desktop: rail 64 px, sidebar 248/64 px, barra 64 px, grid 12 colunas, margens 24–32 px, Bloom Assist 360–420 px (valores candidatos).

POS: catálogo, busca, categorias e carrinho persistente durante troca visual/compacta. Controles touch de 48–56 px propostos. Validar disponibilidade no servidor ao confirmar; mostrar conflitos sem apagar o carrinho.

Kitchen: quadro por estados e comandas; dark inicial proposto, alternativa light, controles 56–64 px. Atualização em tempo real e reconexão; sinalizar dados desatualizados. Estações avançadas ficam para evolução.

Bloom Space, Assist e Signals: identidade única, respostas estruturadas, evidências, previsão com incerteza e propostas para revisão. Estados: repouso, análise, resposta, revisão, indisponível. Comunicação adaptada ao papel, sem mudar fatos ou permissões. Renderizar apenas componentes autorizados e validados.

## 05 / Integração e confiabilidade

Cenário demonstrativo Forno 27: Workspace → POS confirma pedido → reserva de ingredientes → Kitchen inicia preparo e consome reserva → conclui → POS confirma entrega → Management apresenta indicadores → Bloom analisa dados autorizados.

Reserva atômica de todos os ingredientes; impedir estoque negativo, consumo duplicado e vazamento entre unidades. Cancelamento pré-preparo libera reserva; após consumo, não devolver automaticamente ingredientes. IA indisponível não bloqueia operação essencial.

Bloom: níveis L0 observar, L1 analisar, L2 recomendar, L3 preparar para revisão humana. Não executar compras autonomamente. Evidências devem incluir origem, contexto, atualização, limitações e incerteza. Dados e previsões do protótipo são fictícios.

Acessibilidade: meta WCAG 2.2 AA, contraste mínimo 4,5:1 para texto normal e 3:1 para texto grande e indicadores não textuais aplicáveis. Teclado, foco visível, rótulos acessíveis, leitura de estados, zoom, navegação responsiva e movimento reduzido. Verificar com testes manuais e automatizados.

## 06 / Implementação e gates

Signature Hybrid: escolher primitivas acessíveis na fase 07; framework, bibliotecas e monorepo ainda não homologados. Manter tokens independentes da tecnologia. Construir componentes compartilhados antes dos específicos e registrar alterações de design.

Ordem sugerida: tokens e temas → primitives e feedback → shell e contexto → fluxo POS/Kitchen/estoque → dashboard → Bloom → regressão visual e acessibilidade.

Critérios de saída: revisão dos tokens; biblioteca documentada; contraste e teclado testados; layouts em desktop, tablet e mobile web; estados vazios, erro, carregamento e recuperação; fluxo integrado validado; rastreabilidade ao PRD e UX Blueprint.

Pendências: detalhamento das 52 experiências, validação independente do PRD, arquivos vetoriais definitivos (kit local contém PNGs), fonte real, testes de contraste completos, dispositivos reais e backend/IA. Não declarar implementação pronta. Este documento consolida decisões criativas e propostas técnicas, não certifica conformidade ou entrega de software.
