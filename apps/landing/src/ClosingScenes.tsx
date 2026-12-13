import { useState } from 'react'
import {
  ArrowLeft,
  ArrowRight,
  ArrowUp,
  ArrowUpRight,
  ChevronDown,
  Layers3,
  ShieldCheck,
  Store,
} from 'lucide-react'
import { logos } from '@brasea/brand-assets'
import { faqs, navigation, segments } from './content'
import { recordInteraction } from './interaction'
import { bloomMarkDark, heroImage, heroSmall, layersMark, segmentImages } from './visuals'

export function Segments() {
  const [index, setIndex] = useState(0)
  function changeIndex(next: number) {
    setIndex((next + segments.length) % segments.length)
  }

  return (
    <section className="scene wrap segments" aria-labelledby="segments-title" data-reveal>
      <div className="split-heading">
        <div>
          <p className="eyebrow">Feita para a gastronomia</p>
          <h2 id="segments-title">Cada negócio tem seu ritmo.</h2>
        </div>
        <p className="body-copy">
          Da primeira fornada ao último pedido, a tecnologia precisa acompanhar a rotina de quem
          está em serviço.
        </p>
      </div>
      <div className="segments-layout">
        <div className="segment-main" aria-live="polite" aria-atomic="true">
          {segments.map(([name, copy], position) => (
            <figure className="segment-frame" key={name} hidden={index !== position}>
              <div className="segment-photo">
                <img src={segmentImages[position]} width="444" height="444" alt="" loading="lazy" />
              </div>
              <figcaption>
                <h3>{name}</h3>
                <p>{copy}</p>
              </figcaption>
            </figure>
          ))}
        </div>
        <div className="segment-sidebar">
          <div className="segment-picker" role="group" aria-label="Escolher segmento">
            {segments.map(([label], position) => (
              <button
                type="button"
                key={label}
                aria-pressed={index === position}
                onClick={() => changeIndex(position)}
              >
                {label}
                <ArrowUpRight size={17} aria-hidden="true" />
              </button>
            ))}
          </div>
          <div className="carousel-controls">
            <button
              className="icon-button"
              type="button"
              aria-label="Segmento anterior"
              onClick={() => changeIndex(index - 1)}
            >
              <ArrowLeft size={20} aria-hidden="true" />
            </button>
            <button
              className="icon-button"
              type="button"
              aria-label="Próximo segmento"
              onClick={() => changeIndex(index + 1)}
            >
              <ArrowRight size={20} aria-hidden="true" />
            </button>
          </div>
        </div>
      </div>
    </section>
  )
}

export function Foundations() {
  return (
    <section
      className="scene foundations"
      id="sobre"
      aria-labelledby="foundations-title"
      tabIndex={-1}
      data-reveal
    >
      <div className="wrap foundations-grid">
        <div className="foundations-art">
          <img src={layersMark} alt="" width="540" height="540" loading="lazy" />
          <div className="architecture-layers">
            <div>
              <img src={bloomMarkDark} width="29" height="29" alt="" /> Inteligência com revisão
              humana <small>Planejada</small>
            </div>
            <div>
              <Layers3 size={23} aria-hidden="true" /> Ambientes modulares
            </div>
            <div>
              <ShieldCheck size={23} aria-hidden="true" /> Identidade e permissões
            </div>
            <div>
              <Store size={23} aria-hidden="true" /> Organizações e unidades
            </div>
          </div>
        </div>
        <div>
          <p className="eyebrow">Construída com propósito</p>
          <h2 id="foundations-title">Uma base para acompanhar o seu crescimento.</h2>
          <p className="body-copy">
            A BRASEA é desenvolvida pela EMILABS. Sua arquitetura modular permite evoluir cada
            ambiente de acordo com o trabalho de quem administra, atende e produz.
          </p>
          <p className="body-copy">
            Organizações e unidades mantêm seu próprio contexto de operação. As permissões
            consideram o papel da pessoa e as unidades às quais ela tem acesso.
          </p>
        </div>
      </div>
    </section>
  )
}

export function Questions() {
  return (
    <section className="scene wrap faq" id="perguntas" aria-labelledby="faq-title" tabIndex={-1}>
      <div>
        <p className="eyebrow">Perguntas frequentes</p>
        <h2 id="faq-title">Clareza antes da decisão.</h2>
        <p className="body-copy">Conheça a proposta da BRASEA e o estágio de cada ambiente.</p>
      </div>
      <div className="faq-list">
        {faqs.map(([question, answer], index) => (
          <details
            key={question}
            onToggle={(event) => {
              if (event.currentTarget.open) recordInteraction('faq_open', String(index + 1))
            }}
          >
            <summary>
              {question}
              <ChevronDown size={20} aria-hidden="true" />
            </summary>
            <p>{answer}</p>
          </details>
        ))}
      </div>
    </section>
  )
}

export function Closing() {
  return (
    <section className="closing cinematic" aria-labelledby="closing-title" data-reveal>
      <picture className="closing-photo">
        <source media="(max-width: 600px)" srcSet={heroSmall} />
        <img src={heroImage} width="1440" height="960" alt="" loading="lazy" />
      </picture>
      <div className="wrap closing-inner">
        <p className="eyebrow">
          <span /> The Connected Table
        </p>
        <h2 id="closing-title">
          O futuro da gestão gastronômica começa <em>antes de chegar à mesa.</em>
        </h2>
        <a href="#plataforma" className="action" onClick={() => recordInteraction('cta', 'final')}>
          Conheça a plataforma <ArrowUpRight size={19} aria-hidden="true" />
        </a>
      </div>
    </section>
  )
}

export function Footer() {
  return (
    <footer className="site-footer cinematic">
      <div className="wrap footer-inner">
        <div>
          <a href="#inicio" className="wordmark" aria-label="BRASEA, voltar ao início">
            <img src={logos.negativo} width="755" height="205" alt="" />
          </a>
          <p>The Food Service OS · A product by EMILABS.</p>
        </div>
        <nav aria-label="Navegação do rodapé">
          {navigation.map(([label, id]) => (
            <a key={id} href={'#' + id}>
              {label}
            </a>
          ))}
          <a href="#perguntas">FAQ</a>
        </nav>
        <a className="icon-button" href="#inicio" aria-label="Voltar ao início">
          <ArrowUp size={19} aria-hidden="true" />
        </a>
      </div>
    </footer>
  )
}
