import { Link, NavLink, Outlet } from 'react-router'
import { useCart } from '../lib/cart'

const nav = [
  { to: '/', label: '상점', end: true },
  { to: '/orders', label: '주문 내역' },
  { to: '/admin', label: '운영 콘솔' },
  { to: '/how', label: '작동 원리' },
]

export default function Layout() {
  const { count } = useCart()

  return (
    <div className="flex min-h-dvh flex-col">
      <div className="bg-ink-900 text-[12px] text-ink-300">
        <div className="mx-auto flex h-8 max-w-[1200px] items-center justify-between px-5">
          <p><span className="mr-2 font-semibold tracking-[0.12em] text-white">TEST MODE</span>토스페이먼츠 테스트 환경이라 실제로 돈이 나가지 않아요</p>
          <a className="hidden hover:text-white md:block" href="https://github.com/JinIleSon/zerodiff" target="_blank" rel="noreferrer">GitHub</a>
        </div>
      </div>
      <header className="sticky top-0 z-30 border-b border-ink-200 bg-white">
        <div className="mx-auto flex h-16 max-w-[1200px] items-center gap-10 px-5">
          <Link to="/" className="text-[22px] font-black tracking-[-0.06em]">ZERODIFF</Link>
          <nav className="hidden h-full gap-7 md:flex">
            {nav.map((n) => (
              <NavLink key={n.to} to={n.to} end={n.end}
                className={({ isActive }) => `flex items-center border-b-2 text-[15px] font-semibold transition-colors ${isActive ? 'border-ink-900 text-ink-900' : 'border-transparent text-ink-500 hover:text-ink-900'}`}>
                {n.label}
              </NavLink>
            ))}
          </nav>
          <Link to="/cart" className="ml-auto text-[15px] font-semibold">
            장바구니 <span className="mono ml-0.5 text-[13px]">{count}</span>
          </Link>
        </div>
        <nav className="mx-auto flex max-w-[1200px] gap-5 overflow-x-auto px-5 md:hidden">
          {nav.map((n) => (
            <NavLink key={n.to} to={n.to} end={n.end}
              className={({ isActive }) => `shrink-0 border-b-2 pb-2.5 text-[14px] font-semibold ${isActive ? 'border-ink-900 text-ink-900' : 'border-transparent text-ink-500'}`}>
              {n.label}
            </NavLink>
          ))}
        </nav>
      </header>
      <main className="flex-1">
        <Outlet />
      </main>
      <footer className="mt-20 border-t border-ink-900">
        <div className="mx-auto grid max-w-[1200px] gap-8 px-5 py-10 text-[13px] text-ink-500 md:grid-cols-[1fr_auto]">
          <div>
            <p className="text-[15px] font-black tracking-[-0.06em] text-ink-900">ZERODIFF</p>
            <p className="mt-3 max-w-md leading-relaxed">결제 정합성을 다루는 커머스 포트폴리오예요. 중복 결제 차단, 결과 불명 복구, 부분 환불, 웹훅, 일일 대사를 직접 눌러볼 수 있어요.</p>
          </div>
          <div className="flex gap-6 font-medium text-ink-700">
            <Link to="/how" className="hover:text-ink-900">작동 원리</Link>
            <Link to="/admin" className="hover:text-ink-900">운영 콘솔</Link>
            <a href="https://github.com/JinIleSon/zerodiff" target="_blank" rel="noreferrer" className="hover:text-ink-900">GitHub</a>
          </div>
        </div>
      </footer>
    </div>
  )
}
