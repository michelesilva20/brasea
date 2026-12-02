import path from 'node:path'
import { fileURLToPath } from 'node:url'
import type { StorybookConfig } from '@storybook/react-vite'
import tailwindcss from '@tailwindcss/vite'

const repoRoot = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '../../..')

const config: StorybookConfig = {
  stories: ['../src/**/*.stories.@(ts|tsx)', '../../../apps/web/src/**/*.stories.@(ts|tsx)'],
  addons: ['@storybook/addon-docs', '@storybook/addon-a11y'],
  framework: { name: '@storybook/react-vite', options: {} },
  viteFinal: (viteConfig) => {
    viteConfig.plugins = [...(viteConfig.plugins ?? []), tailwindcss()]
    const extra = {
      'react-router': path.join(repoRoot, 'apps/web/node_modules/react-router'),
      '@brasea/ui': path.join(repoRoot, 'packages/ui/src/index.ts'),
    }
    const current = viteConfig.resolve?.alias
    viteConfig.resolve = {
      ...viteConfig.resolve,
      alias: Array.isArray(current)
        ? [
            ...current,
            ...Object.entries(extra).map(([find, replacement]) => ({ find, replacement })),
          ]
        : { ...current, ...extra },
    }
    viteConfig.server = {
      ...viteConfig.server,
      fs: { ...viteConfig.server?.fs, allow: [repoRoot] },
    }
    return viteConfig
  },
}

export default config
