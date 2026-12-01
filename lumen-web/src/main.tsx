import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import dayjs from 'dayjs'
import 'dayjs/locale/zh-cn'
import './global.css'
import App from './App'

// the antd ConfigProvider locale (App.tsx) covers antd's own strings, but the
// picker panels' month names render through dayjs — register zh-cn globally
// (user ask 2026-12-01: the date controls read Chinese, months included)
dayjs.locale('zh-cn')

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <App />
  </StrictMode>,
)
