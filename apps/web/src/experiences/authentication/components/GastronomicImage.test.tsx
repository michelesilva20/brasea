import { fireEvent, render, screen } from '@testing-library/react'
import { GASTRONOMIC_IMAGE_EXPECTED_PATH, GastronomicImage } from './GastronomicImage.tsx'

describe('GastronomicImage', () => {
  it('sem arquivo: exibe placeholder identificado como pendência e informa o caminho esperado', () => {
    render(<GastronomicImage src={null} />)
    expect(screen.getByTestId('gastronomic-image')).toHaveAttribute(
      'data-photo-state',
      'placeholder',
    )
    expect(screen.getByText('Fotografia editorial pendente')).toBeInTheDocument()
    expect(GASTRONOMIC_IMAGE_EXPECTED_PATH).toBe(
      'assets/photography/authentication-gastronomic-editorial.webp',
    )
  })

  it('com arquivo: renderiza imagem decorativa com prioridade de carregamento', () => {
    const { container } = render(<GastronomicImage src="/foto.webp" />)
    const img = container.querySelector('img')!
    expect(img).toHaveAttribute('src', '/foto.webp')
    expect(img).toHaveAttribute('alt', '')
    expect(img).toHaveAttribute('fetchpriority', 'high')
    expect(img).not.toHaveAttribute('loading', 'lazy')
    expect(screen.getByTestId('gastronomic-image')).toHaveAttribute('aria-hidden', 'true')
  })

  it('se a imagem falhar ao carregar, volta ao placeholder', () => {
    const { container } = render(<GastronomicImage src="/quebrada.webp" />)
    fireEvent.error(container.querySelector('img')!)
    expect(screen.getByTestId('gastronomic-image')).toHaveAttribute(
      'data-photo-state',
      'placeholder',
    )
  })

  it('sem prop src, usa a fotografia empacotada (se existir) ou o placeholder', () => {
    render(<GastronomicImage />)
    expect(['image', 'placeholder']).toContain(
      screen.getByTestId('gastronomic-image').getAttribute('data-photo-state'),
    )
  })
})
