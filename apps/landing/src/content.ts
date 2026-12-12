export const navigation = [
  ['Plataforma', 'plataforma'],
  ['Ecossistema', 'ecossistema'],
  ['Bloom AI', 'bloom'],
  ['Sobre', 'sobre'],
] as const

export const environments = [
  {
    name: 'Management',
    stage: 'Implementado em desenvolvimento local',
    text: 'Organiza o cadastro de produtos, categorias, ingredientes e o estoque de cada unidade.',
  },
  {
    name: 'POS',
    stage: 'Planejado',
    text: 'Leva os pedidos do atendimento para a fila de produção.',
  },
  {
    name: 'Kitchen',
    stage: 'Planejado',
    text: 'Organiza a fila de preparo e devolve seu andamento ao atendimento.',
  },
  {
    name: 'Bloom AI',
    stage: 'Planejado',
    text: 'Usa sinais autorizados da operação para preparar recomendações para a gestão.',
  },
] as const

export const productViews = [
  {
    name: 'Visão geral',
    title: 'Organização e unidade no mesmo contexto',
    text: 'O Workspace dá acesso às áreas autorizadas. A visão com indicadores abaixo ilustra a proposta de acompanhamento.',
  },
  {
    name: 'Catálogo',
    title: 'Produtos e categorias organizados',
    text: 'Organize os itens da operação e mantenha dados como SKU, categoria e preço no mesmo cadastro.',
  },
  {
    name: 'Ingredientes',
    title: 'Uma medida para cada ingrediente',
    text: 'Cadastre ingredientes e categorias com unidades próprias para massa, volume ou contagem.',
  },
  {
    name: 'Estoque',
    title: 'Saldo e movimentações por unidade',
    text: 'Acompanhe entradas, ajustes, perdas e contagens com histórico de movimentações.',
  },
] as const

export const orderSteps = [
  ['Pedido registrado', 'O atendimento informa o prato e envia a comanda para preparo.'],
  [
    'Ingredientes consultados',
    'A ficha do prato orienta a consulta dos ingredientes e das quantidades.',
  ],
  ['Produção organizada', 'A cozinha recebe a comanda e organiza a fila de preparo.'],
  ['Preparo acompanhado', 'O atendimento acompanha o andamento do prato.'],
  ['Prato entregue', 'A equipe conclui o atendimento ao pedido.'],
  ['Gestão atualizada', 'O pedido passa a compor os indicadores da operação.'],
] as const

export const segments = [
  [
    'Restaurantes',
    'Entre o salão e a cozinha, acompanhe de perto o que sustenta cada serviço. Cardápios, insumos e estoques precisam acompanhar a mesma rotina.',
  ],
  [
    'Pizzarias',
    'Tamanhos, sabores e ingredientes variam a cada pedido. Uma ficha bem definida ajuda a organizar o preparo e a leitura do consumo.',
  ],
  [
    'Cafeterias',
    'O pico do balcão exige rapidez e consistência. Organizar insumos de alto giro ajuda a manter o serviço em movimento.',
  ],
  [
    'Hamburguerias',
    'Combos e adicionais pedem um catálogo claro e uma comunicação precisa com a chapa.',
  ],
  [
    'Padarias',
    'Lotes, fornadas e vitrines seguem ritmos diferentes. Conhecer os insumos e suas movimentações ajuda a preparar o próximo turno.',
  ],
  [
    'Bares',
    'Durante o serviço, salão e bar precisam acompanhar comandas, bebidas e insumos com agilidade.',
  ],
  [
    'Dark kitchens',
    'Com o foco na entrega, cada etapa entre o preparo e a expedição precisa ser visível para a equipe.',
  ],
] as const

export const faqs = [
  [
    'O que é a BRASEA?',
    'A BRASEA é uma plataforma de gestão gastronômica AI-native desenvolvida pela EMILABS para conectar processos administrativos, operacionais e produtivos de negócios de food service.',
  ],
  [
    'A BRASEA é um ERP para restaurantes?',
    'Sim. A proposta é reunir a gestão do restaurante, o atendimento, a produção e a inteligência operacional em um mesmo sistema.',
  ],
  [
    'Para quais negócios a BRASEA foi projetada?',
    'Restaurantes, pizzarias, cafeterias, hamburguerias, padarias, bares, dark kitchens e redes gastronômicas com uma ou várias unidades.',
  ],
  [
    'Qual é a proposta do Management?',
    'O Management reúne as rotinas de gestão. O desenvolvimento local já inclui produtos, categorias, ingredientes e estoque por unidade. Os indicadores da vitrine são ilustrativos.',
  ],
  [
    'O que são POS e Kitchen?',
    'POS é o ambiente planejado para registrar e acompanhar pedidos. Kitchen é o ambiente planejado para organizar as comandas e acompanhar o preparo.',
  ],
  [
    'O que é Bloom AI?',
    'Bloom é a camada de inteligência planejada para interpretar informações autorizadas, reunir evidências e propor recomendações para revisão humana.',
  ],
  [
    'Como estoque, pedidos e produção se conectam?',
    'Na visão de produto, o pedido orienta a consulta de ingredientes, segue para a fila de preparo e atualiza os indicadores após a entrega. A jornada exibida é conceitual.',
  ],
  [
    'A BRASEA suporta múltiplas unidades?',
    'O desenvolvimento local já permite gerenciar organizações e unidades e aplicar permissões conforme o papel e a unidade de atuação.',
  ],
  [
    'Qual é o estágio atual do produto?',
    'A BRASEA está em desenvolvimento. Identidade, gestão de organizações e unidades, catálogo, ingredientes e estoque compõem o núcleo local. POS, Kitchen e Bloom fazem parte da visão de produto.',
  ],
  [
    'Como conhecer a evolução da BRASEA?',
    'A seção Plataforma apresenta o Management e identifica as demonstrações. O Ecossistema mostra os ambientes previstos e seus estágios.',
  ],
] as const
