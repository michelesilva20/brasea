import {
  ArrowDown,
  ArrowRight,
  ArrowUpRight,
  ClipboardList,
  CookingPot,
  Layers3,
  PackageOpen,
  ScanLine,
  Utensils,
} from 'lucide-react'
import { monograms } from '@brasea/brand-assets'
import { environments, orderSteps } from './content'
import { recordInteraction } from './interaction'
import { bloomMarkDark, heroImage, heroSmall } from './visuals'

const ecosystemIcons = [Layers3, ScanLine, CookingPot, null] as const

export function Hero() {
  return (
    <section className="hero cinematic" id="inicio" aria-labelledby="hero-title" tabIndex={-1}>
      <div className="wrap hero-layout">
        <div className="hero-copy">
          <p className="eyebrow">
            <span /> THE FOOD SERVICE OPERATING SYSTEM
          </p>
          <h1 id="hero-title">
            Tudo começa <em>antes de chegar</em> à mesa<span>.</span>
          </h1>
          <p className="hero-summary">
            Conheça a BRASEA, o ERP AI-native da EMILABS criado para conectar gestão, estoque,
            pedidos e produção de negócios gastronômicos.
          </p>
          <div className="hero-actions">
            <a
              className="action"
              href="#plataforma"
              onClick={() => recordInteraction('cta', 'hero')}
            >
              Conheça a BRASEA <ArrowUpRight aria-hidden="true" size={19} />
            </a>
            <a
              className="text-action"
              href="#ecossistema"
              onClick={() => recordInteraction('cta', 'exploration')}
            >
              Explore o ecossistema <ArrowDown aria-hidden="true" size={17} />
            </a>
          </div>
        </div>
        <figure className="hero-figure">
          <div className="hero-photo">
            <picture>
              <source media="(max-width: 600px)" srcSet={heroSmall} />
              <img
                src={heroImage}
                width="1440"
                height="960"
                alt="Prato artesanal de abóbora tostada e ervas sobre uma mesa de pedra escura"
                fetchPriority="high"
              />
            </picture>
            <div className="plate-ring" aria-hidden="true" />
          </div>
          <div className="photo-label photo-label-stock">
            <PackageOpen size={17} aria-hidden="true" /> Estoque <span>Saldo por unidade</span>
          </div>
          <div className="photo-label photo-label-kitchen">
            <ClipboardList size={17} aria-hidden="true" /> Produção <span>Fila de preparo</span>
          </div>
          <div className="photo-label photo-label-bloom">
            <img src={bloomMarkDark} width="23" height="23" alt="" /> Bloom AI{' '}
            <span>Sinais da operação</span>
          </div>
          <figcaption>
            <span>THE CONNECTED TABLE</span>
            <span>A inteligência por trás de cada prato.</span>
          </figcaption>
        </figure>
      </div>
      <nav className="hero-index" aria-label="Ambientes da BRASEA">
        <div className="wrap hero-index-inner">
          <span className="index-label">UM ECOSSISTEMA</span>
          {environments.map(({ name }, index) => {
            const Icon = ecosystemIcons[index]
            return (
              <a
                key={name}
                href={index === 0 ? '#plataforma' : index === 3 ? '#bloom' : '#jornada'}
              >
                {Icon ? (
                  <Icon size={17} aria-hidden="true" />
                ) : (
                  <img src={bloomMarkDark} width="20" height="20" alt="" />
                )}
                {name} <ArrowUpRight size={13} aria-hidden="true" />
              </a>
            )
          })}
        </div>
      </nav>
    </section>
  )
}

export function InvisibleOperation() {
  return (
    <section className="scene wrap invisible" aria-labelledby="operation-title" data-reveal>
      <div className="invisible-copy">
        <p className="eyebrow">A operação por trás da mesa</p>
        <h2 id="operation-title">Seu cliente vê um prato.</h2>
        <p className="section-subtitle">Você gerencia tudo o que existe por trás dele.</p>
        <p className="body-copy">
          Entre a compra de um ingrediente e a entrega de uma experiência, a equipe precisa
          conciliar estoques, pedidos e produção. Quando cada informação vive em um lugar,
          acompanhar o serviço exige mais esforço.
        </p>
        <a className="text-action" href="#ecossistema">
          E se tudo isso funcionasse como uma única operação?{' '}
          <ArrowDown size={18} aria-hidden="true" />
        </a>
      </div>
      <div className="paper-composition" aria-hidden="true">
        <svg viewBox="0 0 500 360" fill="none" className="paper-orbits">
          <ellipse cx="250" cy="180" rx="224" ry="128" transform="rotate(-18 250 180)" />
          <ellipse cx="250" cy="180" rx="210" ry="96" transform="rotate(26 250 180)" />
        </svg>
        <div className="paper sheet">
          <PackageOpen size={25} />
          <strong>Estoque</strong>
          <span>
            Ingrediente <b>Saldo</b>
          </span>
          <span>
            Tomate <b>2,4 kg</b>
          </span>
          <span>
            Manjericão <b>320 g</b>
          </span>
          <span>
            Farinha <b>8 kg</b>
          </span>
        </div>
        <div className="paper ticket">
          <ClipboardList size={23} />
          <strong>Comanda</strong>
          <span>01 · Mesa 7</span>
          <span>2× Margherita</span>
          <small>Em preparo</small>
        </div>
        <div className="paper prep">
          <Utensils size={19} />
          <strong>Produção</strong>
          <span>Separar → preparar → servir</span>
        </div>
      </div>
    </section>
  )
}

export function Ecosystem() {
  return (
    <section
      className="ecosystem scene"
      id="ecossistema"
      aria-labelledby="ecosystem-title"
      tabIndex={-1}
      data-reveal
    >
      <div className="wrap ecosystem-grid">
        <div className="ecosystem-copy">
          <p className="eyebrow">O ecossistema BRASEA</p>
          <h2 id="ecosystem-title">
            Uma operação.
            <br />
            Infinitas conexões<span>.</span>
          </h2>
          <p className="body-copy">
            Quatro ambientes com papéis complementares, do cadastro do ingrediente à leitura do que
            aconteceu durante o serviço.
          </p>
          <div className="flow-caption">
            <strong>Visão de produto</strong>
            <p>Pedido → Ingredientes → Produção → Entrega → Gestão → Inteligência</p>
          </div>
        </div>
        <div className="ecosystem-map">
          <svg
            className="ecosystem-lines"
            viewBox="0 0 600 390"
            aria-hidden="true"
            fill="none"
            preserveAspectRatio="none"
          >
            <path
              pathLength="1"
              d="M126 90H219Q245 90 250 120L300 195 350 270Q355 300 381 300H474"
            />
            <path
              pathLength="1"
              d="M474 90H381Q355 90 350 120L300 195 250 270Q245 300 219 300H126"
            />
            <circle cx="300" cy="195" r="68" />
          </svg>
          <img
            className="map-mark"
            src={monograms.monoClaro}
            width="171"
            height="224"
            alt=""
            loading="lazy"
          />
          {environments.map(({ name, stage, text }, index) => {
            const Icon = ecosystemIcons[index]
            return (
              <article key={name} className="map-node">
                <div>
                  {Icon ? (
                    <Icon size={18} aria-hidden="true" />
                  ) : (
                    <img src={bloomMarkDark} width="24" height="24" alt="" />
                  )}
                  <h3>{name}</h3>
                </div>
                <p>{text}</p>
                <small>{stage}</small>
              </article>
            )
          })}
        </div>
      </div>
    </section>
  )
}

export function OrderJourney() {
  return (
    <section
      className="scene journey"
      id="jornada"
      aria-labelledby="journey-title"
      tabIndex={-1}
      data-reveal
    >
      <div className="wrap journey-grid">
        <div className="journey-intro">
          <p className="eyebrow">Do pedido à mesa</p>
          <h2 id="journey-title">Do primeiro pedido ao último detalhe.</h2>
          <p className="body-copy">
            Uma comanda do Forno 27 percorre o atendimento, a cozinha e a gestão na visão integrada
            da BRASEA.
          </p>
          <div className="receipt">
            <div>
              <Utensils size={22} aria-hidden="true" />
              <strong>Forno 27</strong>
            </div>
            <p>
              Comanda 027 <span>Mesa 07</span>
            </p>
            <hr />
            <p>
              <strong>Pizza Margherita</strong> <span>1 un.</span>
            </p>
            <small>Cenário fictício · fluxo conceitual</small>
          </div>
        </div>
        <ol className="journey-steps">
          {orderSteps.map(([name, description]) => (
            <li key={name}>
              <h3>{name}</h3>
              <p>{description}</p>
            </li>
          ))}
        </ol>
      </div>
    </section>
  )
}

export function Bloom() {
  return (
    <section
      className="scene bloom cinematic"
      id="bloom"
      aria-labelledby="bloom-title"
      tabIndex={-1}
      data-reveal
    >
      <div className="wrap bloom-grid">
        <div className="bloom-copy">
          <p className="eyebrow">
            <span /> Bloom AI · visão de produto
          </p>
          <h2 id="bloom-title">
            Inteligência que entende a sua operação<span>.</span>
          </h2>
          <p className="body-copy">
            Bloom é a camada de inteligência contextual da BRASEA. Foi projetada para reunir
            informações autorizadas, explicar evidências e preparar recomendações para revisão
            humana.
          </p>
          <div className="bloom-principles">
            <span>Contexto autorizado</span>
            <span>Evidências visíveis</span>
            <span>Decisão humana</span>
          </div>
          <details
            className="insight"
            onToggle={(event) => {
              if (event.currentTarget.open) recordInteraction('bloom_insight', 'stock')
            }}
          >
            <summary>
              <span>Exemplo ilustrativo</span>
              <strong>Tomate com saldo reduzido</strong>
              <ArrowRight size={21} aria-hidden="true" />
            </summary>
            <div>
              <p>
                <strong>Evidências.</strong> A unidade do exemplo registrou consumo acima do
                habitual e tem saldo fictício de 2,4 kg.
              </p>
              <p>
                <strong>Limite.</strong> A leitura depende da contagem, do histórico disponível e da
                unidade selecionada.
              </p>
              <p>
                <strong>Revisão do gestor.</strong> Conferir o saldo físico e avaliar a necessidade
                de reposição. A decisão de compra fica com a pessoa autorizada.
              </p>
            </div>
          </details>
        </div>
        <div className="bloom-art" aria-hidden="true">
          <svg viewBox="0 0 500 500" fill="none">
            <circle cx="250" cy="250" r="203" />
            <circle cx="250" cy="250" r="161" />
            <circle cx="250" cy="250" r="117" />
            <path pathLength="1" d="M0 250h87l39-53h248l39 53h87M250 0v91l54 36v246l-54 36v91" />
          </svg>
          <div className="bloom-symbol">
            {[0, 1, 2, 3].map((index) => (
              <img key={index} src={bloomMarkDark} width="160" height="160" alt="" loading="lazy" />
            ))}
          </div>
          <span className="signal signal-left">Estoque</span>
          <span className="signal signal-top">Gestão</span>
          <span className="signal signal-right">Produção</span>
        </div>
      </div>
    </section>
  )
}
