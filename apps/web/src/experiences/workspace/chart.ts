export interface Point {
  x: number
  y: number
}

/** Converte valores em pontos dentro de uma caixa, com margem opcional no eixo Y. */
export function toPoints(
  values: number[],
  box: { width: number; height: number },
  domain: { min: number; max: number },
): Point[] {
  const step = values.length > 1 ? box.width / (values.length - 1) : 0
  const span = domain.max - domain.min || 1
  return values.map((value, index) => ({
    x: index * step,
    y: box.height - ((value - domain.min) / span) * box.height,
  }))
}

/** Curva suave (Catmull-Rom convertida em Bézier cúbica) que passa por todos os pontos. */
export function smoothPath(points: Point[], tension = 0.18): string {
  const first = points[0]
  if (!first) return ''
  let d = `M${first.x.toFixed(2)} ${first.y.toFixed(2)}`
  for (let i = 0; i < points.length - 1; i += 1) {
    const p0 = points[i - 1] ?? points[i]!
    const p1 = points[i]!
    const p2 = points[i + 1]!
    const p3 = points[i + 2] ?? p2
    const c1x = p1.x + (p2.x - p0.x) * tension
    const c1y = p1.y + (p2.y - p0.y) * tension
    const c2x = p2.x - (p3.x - p1.x) * tension
    const c2y = p2.y - (p3.y - p1.y) * tension
    d += ` C${c1x.toFixed(2)} ${c1y.toFixed(2)} ${c2x.toFixed(2)} ${c2y.toFixed(2)} ${p2.x.toFixed(2)} ${p2.y.toFixed(2)}`
  }
  return d
}

/** Arredonda o domínio para uma escala "bonita" com `ticks` divisões. */
export function niceDomain(
  values: number[],
  ticks = 4,
): { min: number; max: number; step: number } {
  const max = Math.max(...values)
  const rough = max / ticks
  const magnitude = 10 ** Math.floor(Math.log10(rough))
  const normalized = rough / magnitude
  const nice =
    normalized <= 1 ? 1 : normalized <= 2 ? 2 : normalized <= 2.5 ? 2.5 : normalized <= 5 ? 5 : 10
  const step = nice * magnitude
  return { min: 0, max: step * ticks, step }
}
