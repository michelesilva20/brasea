import { readFile, writeFile } from 'node:fs/promises'
import process from 'node:process'
import { URL } from 'node:url'
import { render, socialImage } from '../node_modules/.brasea-render/render.js'

function publicOrigin(value) {
  if (!value) return null
  const url = new URL(value)
  if (
    url.protocol !== 'https:' ||
    url.username ||
    url.password ||
    url.pathname !== '/' ||
    url.search ||
    url.hash
  ) {
    throw new Error('BRASEA_LANDING_ORIGIN deve conter somente a origem HTTPS oficial.')
  }
  return url.origin
}

const escape = (value) =>
  value.replaceAll('&', '&amp;').replaceAll('"', '&quot;').replaceAll('<', '&lt;')
const origin = publicOrigin(process.env.BRASEA_LANDING_ORIGIN)
const publicUrl = origin ? new URL('/', origin).href : null
const title = 'BRASEA | ERP inteligente para restaurantes e food service'
const description =
  'Conheça a BRASEA, plataforma de gestão gastronômica da EMILABS, projetada para conectar gestão, estoque, pedidos e produção com inteligência contextual.'
const image = origin ? new URL(socialImage, origin).href : socialImage
const imageAlt = 'Prato artesanal com abóbora tostada e ervas, campanha The Connected Table.'

const schema = {
  '@context': 'https://schema.org',
  '@graph': [
    { '@type': 'Organization', '@id': '#emilabs', name: 'EMILABS' },
    {
      '@type': 'WebSite',
      '@id': '#site',
      name: 'BRASEA',
      inLanguage: 'pt-BR',
      publisher: { '@id': '#emilabs' },
      ...(publicUrl && { url: publicUrl }),
    },
    {
      '@type': 'WebPage',
      '@id': '#landing',
      name: title,
      description,
      isPartOf: { '@id': '#site' },
      mainEntity: { '@id': '#brasea' },
      inLanguage: 'pt-BR',
      ...(publicUrl && { url: publicUrl }),
    },
    {
      '@type': 'SoftwareApplication',
      '@id': '#brasea',
      name: 'BRASEA',
      description,
      applicationCategory: 'BusinessApplication',
      creator: { '@id': '#emilabs' },
      inLanguage: 'pt-BR',
    },
  ],
}

const meta = (attribute, name, content) =>
  `<meta ${attribute}="${name}" content="${escape(content)}" />`
const metadata = [
  ...(publicUrl
    ? [
        `<link rel="canonical" href="${escape(publicUrl)}" />`,
        meta('property', 'og:url', publicUrl),
      ]
    : []),
  meta('property', 'og:type', 'website'),
  meta('property', 'og:locale', 'pt_BR'),
  meta('property', 'og:site_name', 'BRASEA'),
  meta('property', 'og:title', title),
  meta('property', 'og:description', description),
  meta('property', 'og:image', image),
  meta('property', 'og:image:alt', imageAlt),
  meta('name', 'twitter:card', 'summary_large_image'),
  meta('name', 'twitter:title', title),
  meta('name', 'twitter:description', description),
  meta('name', 'twitter:image', image),
  meta('name', 'twitter:image:alt', imageAlt),
  `<script type="application/ld+json">${JSON.stringify(schema).replaceAll('<', '\\u003c')}</script>`,
].join('\n    ')

const output = new URL('../dist/', import.meta.url)
const document = new URL('index.html', output)
const html = await readFile(document, 'utf8')
if (!html.includes('<!-- landing -->') || !html.includes('<!-- metadata -->')) {
  throw new Error('Marcadores de prerender ausentes no HTML da landing.')
}

await writeFile(
  document,
  html
    .replace('<!-- landing -->', () => render())
    .replace('<!-- metadata -->', () => metadata)
    .replace(
      'content="noindex, nofollow"',
      publicUrl ? 'content="index, follow"' : 'content="noindex, nofollow"',
    ),
)

const robots = publicUrl
  ? `User-agent: *\nAllow: /\nSitemap: ${publicUrl}sitemap.xml\n`
  : 'User-agent: *\nDisallow: /\n'
await writeFile(new URL('robots.txt', output), robots)
if (publicUrl) {
  const sitemap = `<?xml version="1.0" encoding="UTF-8"?>\n<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9"><url><loc>${escape(publicUrl)}</loc></url></urlset>\n`
  await writeFile(new URL('sitemap.xml', output), sitemap)
}
