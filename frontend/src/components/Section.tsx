import type { ReactNode } from 'react'

export function Page({ children, narrow = false }: { children: ReactNode; narrow?: boolean }) {
  return <div className={`mx-auto px-5 py-10 md:py-12 ${narrow ? 'max-w-3xl' : 'max-w-[1200px]'}`}>{children}</div>
}

/** 굵은 아래 선으로 구역을 나누는 제목 */
export function Title({ eyebrow, children, sub, aside }: { eyebrow?: ReactNode; children: ReactNode; sub?: ReactNode; aside?: ReactNode }) {
  return (
    <div className="mb-8 border-b-2 border-ink-900 pb-4">
      {eyebrow && <p className="eyebrow mb-2">{eyebrow}</p>}
      <div className="flex flex-wrap items-end justify-between gap-3">
        <h1 className="text-[26px] font-bold leading-tight tracking-[-0.03em] md:text-[30px]">{children}</h1>
        {aside}
      </div>
      {sub && <p className="mt-2 text-[15px] text-ink-500">{sub}</p>}
    </div>
  )
}

/** 본문 안의 작은 구역 제목 */
export function Heading({ children, aside }: { children: ReactNode; aside?: ReactNode }) {
  return (
    <div className="mb-3 flex items-center justify-between border-b border-ink-900 pb-2.5">
      <h2 className="text-[15px] font-bold">{children}</h2>
      {aside}
    </div>
  )
}

const stepNames = ['장바구니', '주문·결제', '결제 완료']

/** 결제 흐름 단계 표시 */
export function Steps({ current }: { current: 0 | 1 | 2 }) {
  return (
    <ol className="mb-6 flex items-center gap-2 text-[13px]">
      {stepNames.map((s, i) => (
        <li key={s} className={`flex items-center gap-2 ${i === current ? 'font-bold text-ink-900' : 'text-ink-400'}`}>
          <span className="mono text-[11px]">{String(i + 1).padStart(2, '0')}</span>{s}
          {i < stepNames.length - 1 && <span className="text-ink-300">›</span>}
        </li>
      ))}
    </ol>
  )
}

export function Row({ label, children, strong = false }: { label: ReactNode; children: ReactNode; strong?: boolean }) {
  return (
    <div className={`flex items-center justify-between gap-4 py-2 ${strong ? 'text-[17px] font-bold' : 'text-[14px]'}`}>
      <span className={strong ? '' : 'text-ink-500'}>{label}</span>
      <span className="text-right">{children}</span>
    </div>
  )
}

export function Spinner({ className = '' }: { className?: string }) {
  return <span className={`inline-block size-4 animate-spin rounded-full border-2 border-current border-r-transparent ${className}`} />
}

export function ErrorBox({ error }: { error: unknown }) {
  const message = error instanceof Error ? error.message : '문제가 생겼어요.'
  return <div className="border-l-2 border-accent bg-ink-50 px-4 py-3 text-[14px] text-ink-800">{message}</div>
}
