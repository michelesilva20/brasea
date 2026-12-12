import { useRef, useState, type KeyboardEvent } from 'react'
import { Boxes, ChartNoAxesCombined, Layers3, PackageOpen } from 'lucide-react'
import { productViews } from './content'
import { recordInteraction } from './interaction'
import { catalogImage, ingredientsImage, workspaceImage } from './visuals'

const viewIcons = [ChartNoAxesCombined, Layers3, Boxes, PackageOpen]
const screenshots = [
  {
    src: workspaceImage,
    alt: 'Visão geral da unidade fictícia Forno 27 com menu lateral, indicadores e gráfico de atividade.',
  },
  {
    src: catalogImage,
    alt: 'Tela de Produtos com busca, filtros e listagem de produtos e categorias.',
  },
  {
    src: ingredientsImage,
    alt: 'Tela de Ingredientes com busca, filtros e listagem por dimensão e unidade de medida.',
  },
]

function StockPreview() {
  return (
    <div className="stock-preview">
      <div>
        <small>Forno 27 · Unidade Centro</small>
        <strong>Estoque</strong>
        <p>Saldo de ingredientes por unidade</p>
      </div>
      <table>
        <thead>
          <tr>
            <th scope="col">Ingrediente</th>
            <th scope="col">Categoria</th>
            <th scope="col">Saldo</th>
          </tr>
        </thead>
        <tbody>
          <tr>
            <th scope="row">Farinha de trigo</th>
            <td>Mercearia</td>
            <td>8 kg</td>
          </tr>
          <tr>
            <th scope="row">Muçarela</th>
            <td>Laticínios</td>
            <td>4,5 kg</td>
          </tr>
          <tr>
            <th scope="row">Tomate</th>
            <td>Hortifruti</td>
            <td>2,4 kg</td>
          </tr>
          <tr>
            <th scope="row">Manjericão</th>
            <td>Hortifruti</td>
            <td>320 g</td>
          </tr>
        </tbody>
      </table>
    </div>
  )
}

export function ProductShowcase() {
  const [active, setActive] = useState(0)
  const tabs = useRef<(HTMLButtonElement | null)[]>([])
  const count = productViews.length
  function select(index: number) {
    setActive(index)
    recordInteraction('product_view', productViews[index]?.name ?? '')
  }

  function onKeyDown(event: KeyboardEvent<HTMLButtonElement>) {
    const next = {
      ArrowRight: (active + 1) % count,
      ArrowLeft: (active - 1 + count) % count,
      Home: 0,
      End: count - 1,
    }[event.key]
    if (next === undefined) return
    event.preventDefault()
    select(next)
    tabs.current[next]?.focus()
  }

  return (
    <section
      className="scene product"
      id="plataforma"
      aria-labelledby="product-title"
      tabIndex={-1}
      data-reveal
    >
      <div className="wrap">
        <div className="split-heading">
          <div>
            <p className="eyebrow">BRASEA Management</p>
            <h2 id="product-title">
              Enxergue o negócio
              <br /> por inteiro<span>.</span>
            </h2>
          </div>
          <p className="body-copy">
            Explore o ambiente de gestão. Produtos, categorias, ingredientes e estoque por unidade
            já integram o núcleo em desenvolvimento local.
          </p>
        </div>
        <div className="product-tabs" role="tablist" aria-label="Telas do Management">
          {productViews.map(({ name }, index) => {
            const Icon = viewIcons[index] ?? Layers3
            return (
              <button
                type="button"
                key={name}
                id={'tab-' + index}
                role="tab"
                aria-controls={'panel-' + index}
                aria-selected={active === index}
                tabIndex={active === index ? 0 : -1}
                ref={(button) => {
                  tabs.current[index] = button
                }}
                onKeyDown={onKeyDown}
                onClick={() => select(index)}
              >
                <Icon size={18} aria-hidden="true" /> {name}
              </button>
            )
          })}
        </div>
        {productViews.map(({ name, title, text }, index) => {
          const screenshot = screenshots[index]
          return (
            <div
              key={name}
              id={'panel-' + index}
              role="tabpanel"
              aria-labelledby={'tab-' + index}
              hidden={active !== index}
              tabIndex={0}
            >
              <figure className="product-window">
                <div className="window-bar">
                  <span aria-hidden="true">
                    <i />
                    <i />
                    <i />
                  </span>
                  <strong>BRASEA / {name}</strong>
                  <small>Dados fictícios</small>
                </div>
                {screenshot ? (
                  <img
                    className="product-capture"
                    src={screenshot.src}
                    width="1200"
                    height="750"
                    alt={screenshot.alt}
                    loading="lazy"
                  />
                ) : (
                  <StockPreview />
                )}
                <figcaption>
                  <strong>{title}</strong>
                  <span>{text}</span>
                </figcaption>
              </figure>
            </div>
          )
        })}
      </div>
    </section>
  )
}
