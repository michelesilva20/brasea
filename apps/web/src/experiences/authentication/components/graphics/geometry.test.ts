import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import {
  BLOOM_PETAL_PATH,
  BLOOM_ROTATIONS,
  BLOOM_SCALE,
  CURVE_PATHS,
  LAYER_RECT,
  LAYER_STEPS,
  RHYTHM_PATHS,
  SIGNAL_CENTER,
  SIGNAL_CORE_RADIUS,
  SIGNAL_RADII,
  TILE_PATH,
  TILE_TRANSFORMS,
} from './geometry.ts'

const svg = (name: string) =>
  readFileSync(resolve(process.cwd(), 'assets/creative/svg', `${name}.svg`), 'utf8')

const all = (source: string, pattern: RegExp) => [...source.matchAll(pattern)].map((m) => m[1]!)

describe('geometria da composição editorial x SVGs oficiais', () => {
  it('bloom.svg: traçado da pétala, rotações e escala', () => {
    const source = svg('bloom')
    expect(new Set(all(source, /<path[^>]* d="([^"]+)"/g))).toEqual(new Set([BLOOM_PETAL_PATH]))
    expect(all(source, /rotate\((\d+)\)/g).map(Number)).toEqual([...BLOOM_ROTATIONS])
    expect(source).toContain(`scale(${String(BLOOM_SCALE).replace('0.', '.')})`)
  })

  it('signals.svg: raios, núcleo e centro', () => {
    const source = svg('signals')
    const radii = all(source, /<circle[^>]* r="(\d+)" fill="none"/g).map(Number)
    expect(radii).toEqual([...SIGNAL_RADII])
    expect(source).toContain(`r="${SIGNAL_CORE_RADIUS}"`)
    expect(source).toContain(`cx="${SIGNAL_CENTER}" cy="${SIGNAL_CENTER}"`)
  })

  it('tiles.svg: forma e transformações', () => {
    const source = svg('tiles')
    expect(new Set(all(source, /<path[^>]* d="([^"]+)"/g))).toEqual(new Set([TILE_PATH]))
    expect(all(source, /<path transform="([^"]+)"/g)).toEqual([...TILE_TRANSFORMS])
  })

  it('layers.svg: retângulo, deslocamentos e rotações', () => {
    const source = svg('layers')
    const rects = [
      ...source.matchAll(
        /<rect x="(\d+)" y="(\d+)" width="(\d+)" height="(\d+)" rx="(\d+)" transform="rotate\((\d+) 80 80\)"/g,
      ),
    ]
    expect(rects).toHaveLength(LAYER_STEPS.length)
    rects.forEach((match, index) => {
      const step = LAYER_STEPS[index]!
      expect(Number(match[1])).toBe(LAYER_RECT.x + step.dx)
      expect(Number(match[2])).toBe(LAYER_RECT.y + step.dy)
      expect(Number(match[3])).toBe(LAYER_RECT.width)
      expect(Number(match[4])).toBe(LAYER_RECT.height)
      expect(Number(match[5])).toBe(LAYER_RECT.rx)
      expect(Number(match[6])).toBe(step.rotate)
    })
  })

  it('rhythm.svg: as sete curvas', () => {
    expect(all(svg('rhythm'), /<path d="([^"]+)"/g)).toEqual([...RHYTHM_PATHS])
  })

  it('curves.svg: as duas curvas', () => {
    expect(all(svg('curves'), /<path[^>]* d="([^"]+)"/g)).toEqual([...CURVE_PATHS])
  })
})
