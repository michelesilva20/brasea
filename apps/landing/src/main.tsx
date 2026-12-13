import { createRoot, hydrateRoot } from 'react-dom/client'
import '@fontsource/poppins/latin-400.css'
import '@fontsource/poppins/latin-500.css'
import '@fontsource/poppins/latin-600.css'
import '@fontsource/poppins/latin-700.css'
import '@brasea/design-tokens/tokens.css'
import './styles.css'
import { Landing } from './Landing'

const root = document.getElementById('root')
if (root?.firstElementChild) hydrateRoot(root, <Landing />)
else if (root) createRoot(root).render(<Landing />)
