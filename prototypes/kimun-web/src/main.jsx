import { createRoot } from 'react-dom/client'
import 'prosemirror-view/style/prosemirror.css'
import './style.css'
import { App } from './App.jsx'

createRoot(document.getElementById('app')).render(<App />)
