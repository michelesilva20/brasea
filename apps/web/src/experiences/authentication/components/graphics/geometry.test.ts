import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import {
  BLOOM_PETAL_PATH,
  BLOOM_ROTATIONS,
  SIGNATURE_PETAL_ROTATION,
  SIGNATURE_PETAL_VIEWBOX,
} from './geometry.ts'

const svg = (name: string) =>
  readFileSync(resolve(process.cwd(), 'assets/creative/svg', `${name}.svg`), 'utf8')

const all = (source: string, pattern: RegExp) => [...source.matchAll(pattern)].map((m) => m[1]!)

describe('geometria da Signature Petal x SVG oficial do Bloom', () => {
  it('bloom.svg: o traçado da pétala é idêntico ao oficial', () => {
    const source = svg('bloom')
    expect(new Set(all(source, /<path[^>]* d="([^"]+)"/g))).toEqual(new Set([BLOOM_PETAL_PATH]))
    expect(all(source, /rotate\((\d+)\)/g).map(Number)).toEqual([...BLOOM_ROTATIONS])
  })

  it('a rotação da assinatura é uma das rotações oficiais do Bloom', () => {
    expect(BLOOM_ROTATIONS).toContain(SIGNATURE_PETAL_ROTATION)
  })

  it('a caixa delimitadora cobre a pétala rotacionada (cálculo das curvas quadráticas)', () => {
    // P0 (0,0), C (-70,-5), P1 (-55,-65); segunda curva: P1, C (8,-65), P0.
    const quad = (a: number, b: number, c: number, t: number) =>
      (1 - t) ** 2 * a + 2 * (1 - t) * t * b + t ** 2 * c
    const points: [number, number][] = []
    for (let i = 0; i <= 200; i++) {
      const t = i / 200
      points.push([quad(0, -70, -55, t), quad(0, -5, -65, t)])
      points.push([quad(-55, 8, 0, t), quad(-65, -65, 0, t)])
    }
    // rotate(90): (x, y) -> (-y, x)
    const rotated = points.map(([x, y]) => [-y, x] as const)
    const xs = rotated.map(([x]) => x)
    const ys = rotated.map(([, y]) => y)
    const [vx, vy, vw, vh] = SIGNATURE_PETAL_VIEWBOX.split(' ').map(Number) as [
      number,
      number,
      number,
      number,
    ]
    expect(vx).toBeLessThanOrEqual(Math.min(...xs))
    expect(vy).toBeLessThanOrEqual(Math.min(...ys))
    expect(vx + vw).toBeGreaterThanOrEqual(Math.max(...xs))
    expect(vy + vh).toBeGreaterThanOrEqual(Math.max(...ys))
  })
})
