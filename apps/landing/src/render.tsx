import { renderToString } from 'react-dom/server'
import { Landing } from './Landing'
import { heroImage } from './visuals'

export const render = () => renderToString(<Landing />)
export const socialImage = heroImage
