import type { Preview } from '@storybook/react-vite'
import '@fontsource/poppins/latin-400.css'
import '@fontsource/poppins/latin-500.css'
import '@fontsource/poppins/latin-600.css'
import '@fontsource/poppins/latin-700.css'
import '@fontsource/poppins/latin-800.css'
import './preview.css'
import { ThemeProvider } from '../src/theme/ThemeProvider.tsx'

const preview: Preview = {
  globalTypes: {
    theme: {
      description: 'Tema BRASEA',
      toolbar: {
        title: 'Tema',
        icon: 'circlehollow',
        items: [
          { value: 'light', title: 'Claro' },
          { value: 'dark', title: 'Escuro' },
        ],
        dynamicTitle: true,
      },
    },
  },
  initialGlobals: { theme: 'light' },
  decorators: [
    (Story, context) => {
      const theme = context.globals['theme'] === 'dark' ? 'dark' : 'light'
      document.documentElement.dataset['theme'] = theme
      return (
        <ThemeProvider key={theme} defaultMode={theme} storageKey="brasea.storybook.theme">
          <div className="min-h-40 bg-canvas p-6 text-fg">
            <Story />
          </div>
        </ThemeProvider>
      )
    },
  ],
  parameters: {
    layout: 'fullscreen',
    controls: { expanded: true },
    a11y: { test: 'error' },
  },
}

export default preview
