import { describe, expect, it } from 'vitest'
import {
  CANONICAL_UNIT,
  dimensionLabel,
  isCompatible,
  isDimension,
  isUnit,
  keepCompatibleUnit,
  unitLabel,
  unitsOf,
} from './measurement.ts'

describe('modelo dimensional na interface', () => {
  it('oferece só as unidades da dimensão escolhida', () => {
    expect(unitsOf('MASS')).toEqual(['MG', 'G', 'KG'])
    expect(unitsOf('VOLUME')).toEqual(['ML', 'L'])
    expect(unitsOf('COUNT')).toEqual(['UNIT'])
  })

  it('usa a mesma unidade canônica do domínio', () => {
    expect(CANONICAL_UNIT).toEqual({ MASS: 'G', VOLUME: 'ML', COUNT: 'UNIT' })
  })

  it('recusa unidade de outra dimensão', () => {
    expect(isCompatible('MASS', 'KG')).toBe(true)
    expect(isCompatible('MASS', 'L')).toBe(false)
    expect(isCompatible('COUNT', 'G')).toBe(false)
    expect(keepCompatibleUnit('VOLUME', 'KG')).toBe('')
    expect(keepCompatibleUnit('VOLUME', 'L')).toBe('L')
    expect(keepCompatibleUnit('', 'KG')).toBe('KG')
  })

  it('valida valores vindos de filtros e rotula em português', () => {
    expect(isDimension('WEIGHT')).toBe(false)
    expect(isUnit('OZ')).toBe(false)
    expect(isUnit('toString')).toBe(false)
    expect(dimensionLabel('COUNT')).toBe('Contagem')
    expect(unitLabel('ML')).toBe('mililitro (mL)')
  })
})
