import { Link, NavLink, Outlet } from 'react-router'
import { Moon, ShoppingBag, Sun } from 'lucide-react'
import { useState } from 'react'
import { useCart } from '../lib/cart'

const nav = [
  { to: '/', label: '상점', end: true },
  { to: '/orders', label: '주문 내역' },
  { to: '/admin', label: '운영 콘솔' },
  { to: '/how', label: '작동 원리' },
]

export default function Layout() {
  const { count } = useCart()
  const [dark, setDark] = useState(() => document.documentElement.classList.contains('dark'))

  const toggleTheme = () => {
    const next = !dark
    document.documentElement.classList.toggle('dark', next)
    localStorage.theme = next ? 'dark' : 'light'
    setDark(next)
  }

  return (
    <div className="min-h-dvh flex flex-col">
      <header className="sticky top-0 z-30 border-b border-ink-100 bg-white/80 backdrop-blur-xl dark:border-ink-900 dark:bg-ink-950/80">
        <div className="mx-auto flex h-16 max-w-6xl items-center gap-6 px-5">
          <Link to="/" className="flex items-center gap-2 text-lg font-bold tracking-tight">
            <img src="/favicon.svg" alt="" className="size-7" />
            Zerodiff
          </Link>
          <nav className="hidden gap-1 md:flex">
            {nav.map((n) => (
              <NavLink key={n.to} to={n.to} end={n.end}
                className={({ isActive }) => `rounded-xl px-3 py-2 text-[15px] font-medium transition ${isActive ? 'text-ink-900 dark:text-white' : 'text-ink-500 hover:text-ink-900 dark:hover:text-white'}`}>
                {n.label}
              </NavLink>
            ))}
          </nav>
          <div className="ml-auto flex items-center gap-1">
            <button onClick={toggleTheme} aria-label="테마 바꾸기" className="grid size-10 place-items-center rounded-xl text-ink-600 hover:bg-ink-100 dark:text-ink-300 dark:hover:bg-ink-900">
              {dark ? <Sun size={20} /> : <Moon size={20} />}
            </button>
            <Link to="/cart" aria-label="장바구니" className="relative grid size-10 place-items-center rounded-xl text-ink-700 hover:bg-ink-100 dark:text-ink-200 dark:hover:bg-ink-900">
              <ShoppingBag size={20} />
              {count > 0 && (
                <span className="absolute right-1 top-1 grid min-w-4.5 h-4.5 place-items-center rounded-full bg-brand-500 px-1 text-[11px] font-bold text-white">{count}</span>
              )}
            </Link>
          </div>
        </div>
        <nav className="mx-auto flex max-w-6xl gap-1 overflow-x-auto px-3 pb-2 md:hidden">
          {nav.map((n) => (
            <NavLink key={n.to} to={n.to} end={n.end}
              className={({ isActive }) => `shrink-0 rounded-full px-3.5 py-1.5 text-sm font-medium ${isActive ? 'bg-ink-900 text-white dark:bg-white dark:text-ink-900' : 'text-ink-500'}`}>
              {n.label}
            </NavLink>
          ))}
        </nav>
      </header>
      <main className="flex-1">
        <Outlet />
      </main>
      <footer className="border-t border-ink-100 py-10 text-sm text-ink-500 dark:border-ink-900">
        <div className="mx-auto max-w-6xl px-5 flex flex-col gap-1 md:flex-row md:justify-between">
          <p>Zerodiff · 결제 정합성 커머스 포트폴리오. 실제 결제는 일어나지 않는 테스트 환경이에요.</p>
          <a className="hover:text-ink-900 dark:hover:text-white" href="https://github.com/JinIleSon/zerodiff" target="_blank" rel="noreferrer">GitHub</a>
        </div>
      </footer>
    </div>
  )
}
