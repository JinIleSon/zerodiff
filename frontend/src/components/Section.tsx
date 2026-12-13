import type { ReactNode } from 'react'

export function Page({ children, narrow = false }: { children: ReactNode; narrow?: boolean }) {
  return <div className={`mx-auto px-5 py-10 md:py-14 ${narrow ? 'max-w-2xl' : 'max-w-6xl'}`}>{children}</div>
}

export function Title({ eyebrow, children, sub }: { eyebrow?: string; children: ReactNode; sub?: ReactNode }) {
  return (
    <div className="mb-8">
      {eyebrow && <p className="mb-2 text-sm font-semibold text-brand-500">{eyebrow}</p>}
      <h1 className="text-[28px] font-bold leading-tight tracking-tight md:text-4xl">{children}</h1>
      {sub && <p className="mt-3 text-ink-500 md:text-lg">{sub}</p>}
    </div>
  )
}

export function Spinner({ className = '' }: { className?: string }) {
  return <span className={`inline-block size-5 animate-spin rounded-full border-2 border-current border-r-transparent ${className}`} />
}

export function ErrorBox({ error }: { error: unknown }) {
  const message = error instanceof Error ? error.message : '문제가 생겼어요.'
  return <div className="card p-5 text-rose-600 dark:text-rose-400">{message}</div>
}
