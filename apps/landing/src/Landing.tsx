import { Closing, Footer, Foundations, Questions, Segments } from './ClosingScenes'
import { Header } from './Header'
import { Bloom, Ecosystem, Hero, InvisibleOperation, OrderJourney } from './Narrative'
import { ProductShowcase } from './ProductShowcase'
import { useSectionMotion } from './interaction'

export function Landing() {
  useSectionMotion()
  return (
    <>
      <a className="skip-link" href="#conteudo">
        Pular para o conteúdo
      </a>
      <Header />
      <main id="conteudo" tabIndex={-1}>
        <Hero />
        <InvisibleOperation />
        <Ecosystem />
        <ProductShowcase />
        <OrderJourney />
        <Bloom />
        <Segments />
        <Foundations />
        <Questions />
        <Closing />
      </main>
      <Footer />
    </>
  )
}
