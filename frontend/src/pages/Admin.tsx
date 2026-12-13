import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Link } from 'react-router'
import { useState } from 'react'
import { Play, RefreshCcw } from 'lucide-react'
import { api } from '../api/client'
import type { PaymentStatus } from '../api/types'
import { Page, Spinner, Title } from '../components/Section'
import StatusBadge from '../components/StatusBadge'
import { dateTime, shortId, won } from '../lib/format'

const tabs = ['결제', '대사', '웹훅'] as const
const filters: { value: string; label: string }[] = [
  { value: '', label: '전체' },
  { value: 'UNKNOWN', label: '확인 중' },
  { value: 'DONE', label: '완료' },
  { value: 'PARTIAL_CANCELED', label: '부분 취소' },
  { value: 'CANCELED', label: '취소' },
  { value: 'ABORTED', label: '실패' },
  { value: 'REVIEW', label: '수동 확인' },
]
const mismatchLabel: Record<string, string> = {
  MISSING_INTERNALLY: '우리 DB에 없음', MISSING_AT_PG: 'PG에 없음', STATUS_MISMATCH: '상태 불일치',
  AMOUNT_MISMATCH: '금액 불일치', BALANCE_MISMATCH: '잔액 불일치',
}

export default function Admin() {
  const [tab, setTab] = useState<(typeof tabs)[number]>('결제')
  const summary = useQuery({ queryKey: ['admin', 'summary'], queryFn: api.admin.summary, refetchInterval: 5000 })
  const s = summary.data

  return (
    <Page>
      <Title eyebrow="운영 콘솔" sub="결제 상태, 대사 결과, 웹훅 수신 내역을 한눈에 봐요. 데모라 누구나 볼 수 있어요.">정합성 대시보드</Title>
      <div className="grid grid-cols-2 gap-3 md:grid-cols-4">
        <Kpi label="결제 완료" value={s ? s.byStatus.DONE + s.byStatus.PARTIAL_CANCELED : undefined} />
        <Kpi label="확인 중(결과 불명)" value={s ? s.byStatus.UNKNOWN + s.byStatus.IN_PROGRESS : undefined} tone="amber" />
        <Kpi label="미해결 대사 불일치" value={s?.unresolvedMismatches} tone="rose" />
        <Kpi label="수동 확인 필요" value={s?.manualReview} tone="rose" />
      </div>

      <div className="mt-10 flex gap-1 rounded-2xl bg-ink-100 p-1 dark:bg-ink-900 w-fit">
        {tabs.map((t) => (
          <button key={t} onClick={() => setTab(t)}
            className={`rounded-xl px-5 py-2 text-sm font-semibold transition ${tab === t ? 'bg-white shadow-sm dark:bg-ink-700' : 'text-ink-500'}`}>{t}</button>
        ))}
      </div>
      <div className="mt-6">
        {tab === '결제' && <PaymentsTab />}
        {tab === '대사' && <ReconciliationTab />}
        {tab === '웹훅' && <WebhooksTab />}
      </div>
    </Page>
  )
}

function Kpi({ label, value, tone }: { label: string; value?: number; tone?: 'amber' | 'rose' }) {
  const color = value && tone === 'amber' ? 'text-amber-500' : value && tone === 'rose' ? 'text-rose-500' : ''
  return (
    <div className="card p-5">
      <p className="label">{label}</p>
      <p className={`mt-1 text-3xl font-bold ${color}`}>{value ?? '–'}</p>
    </div>
  )
}

function PaymentsTab() {
  const qc = useQueryClient()
  const [filter, setFilter] = useState('')
  const payments = useQuery({ queryKey: ['admin', 'payments', filter], queryFn: () => api.admin.payments(filter), refetchInterval: 5000 })
  const recover = useMutation({ mutationFn: api.admin.runRecovery, onSuccess: () => qc.invalidateQueries({ queryKey: ['admin'] }) })

  return (
    <>
      <div className="flex flex-wrap items-center gap-2">
        {filters.map((f) => (
          <button key={f.value} onClick={() => setFilter(f.value)}
            className={`rounded-full px-3.5 py-1.5 text-sm font-medium ${filter === f.value ? 'bg-ink-900 text-white dark:bg-white dark:text-ink-900' : 'bg-ink-100 text-ink-600 dark:bg-ink-900 dark:text-ink-300'}`}>{f.label}</button>
        ))}
        <button className="btn-ghost btn-sm ml-auto" disabled={recover.isPending} onClick={() => recover.mutate()}>
          <RefreshCcw size={15} /> 복구 지금 실행
        </button>
      </div>
      {recover.data && <p className="mt-2 text-sm text-ink-500">복구 대상 {recover.data.processed}건을 처리했어요.</p>}
      <div className="mt-4 overflow-x-auto rounded-3xl border border-ink-100 dark:border-ink-900">
        <table className="w-full min-w-[720px] text-sm">
          <thead className="bg-ink-50 text-left text-ink-500 dark:bg-ink-900">
            <tr><Th>주문번호</Th><Th>상태</Th><Th className="text-right">금액</Th><Th className="text-right">잔액</Th><Th>복구 확인</Th><Th>갱신</Th></tr>
          </thead>
          <tbody className="divide-y divide-ink-100 dark:divide-ink-900">
            {payments.data?.map((p) => (
              <tr key={p.orderNumber} className="hover:bg-ink-50 dark:hover:bg-ink-900/50">
                <Td><Link className="font-mono text-brand-500" to={`/orders/${p.orderNumber}`}>{p.orderNumber}</Link></Td>
                <Td><span className="flex items-center gap-1.5"><StatusBadge status={p.status as PaymentStatus} />{p.manualReview && <span className="chip bg-rose-50 text-rose-600 dark:bg-rose-950">수동</span>}</span></Td>
                <Td className="text-right">{won(p.amount)}</Td>
                <Td className="text-right">{won(p.balanceAmount)}</Td>
                <Td>{p.checkCount > 0 ? `${p.checkCount}회 · 다음 ${dateTime(p.nextCheckAt)}` : '-'}</Td>
                <Td className="text-ink-500">{dateTime(p.updatedAt)}</Td>
              </tr>
            ))}
          </tbody>
        </table>
        {payments.isLoading && <div className="p-6"><Spinner /></div>}
        {payments.data?.length === 0 && <p className="p-6 text-ink-500">해당하는 결제가 없어요.</p>}
      </div>
    </>
  )
}

function ReconciliationTab() {
  const qc = useQueryClient()
  const runs = useQuery({ queryKey: ['admin', 'runs'], queryFn: api.admin.runs })
  const [selected, setSelected] = useState<number | null>(null)
  const runId = selected ?? runs.data?.[0]?.id ?? null
  const items = useQuery({ queryKey: ['admin', 'items', runId], queryFn: () => api.admin.items(runId!), enabled: runId != null })
  const run = useMutation({
    mutationFn: api.admin.runReconciliation,
    onSuccess: (r) => { setSelected(r.id); qc.invalidateQueries({ queryKey: ['admin'] }) },
  })
  const resolve = useMutation({ mutationFn: api.admin.resolve, onSuccess: () => qc.invalidateQueries({ queryKey: ['admin'] }) })

  return (
    <div className="grid gap-6 md:grid-cols-[280px_1fr]">
      <div>
        <button className="btn-primary w-full" disabled={run.isPending} onClick={() => run.mutate()}>
          {run.isPending ? <Spinner /> : <><Play size={16} /> 오늘 거래 대사 실행</>}
        </button>
        <p className="mt-2 text-xs text-ink-400">매일 새벽 4시(KST)에 전날 거래를 자동으로 대사해요.</p>
        <ul className="mt-4 space-y-2">
          {runs.data?.map((r) => (
            <li key={r.id}>
              <button onClick={() => setSelected(r.id)}
                className={`w-full rounded-2xl p-4 text-left transition ${runId === r.id ? 'bg-brand-50 ring-2 ring-brand-500 dark:bg-brand-500/10' : 'bg-ink-50 dark:bg-ink-900'}`}>
                <div className="flex items-center justify-between text-sm"><span className="font-semibold">#{r.id} · {r.targetDate}</span><StatusBadge status={r.status} raw /></div>
                <p className="mt-1 text-xs text-ink-500">PG {r.pgCount} · 우리 {r.internalCount} · 일치 {r.matchedCount} · <b className={r.mismatchCount ? 'text-rose-500' : ''}>불일치 {r.mismatchCount}</b></p>
                <p className="text-xs text-ink-400">{r.trigger === 'MANUAL' ? '수동' : '자동'} · {dateTime(r.startedAt)}</p>
              </button>
            </li>
          ))}
        </ul>
        {runs.data?.length === 0 && <p className="mt-4 text-sm text-ink-500">아직 실행한 대사가 없어요.</p>}
      </div>
      <div>
        {runId == null ? <p className="text-ink-500">대사를 실행하면 결과가 여기에 나와요.</p> : (
          <>
            {items.data?.length === 0 && <div className="card p-8 text-center"><p className="text-4xl">0</p><p className="mt-2 text-ink-500">PG와 우리 기록이 모두 일치해요.</p></div>}
            <ul className="space-y-3">
              {items.data?.map((i) => (
                <li key={i.id} className="card p-5">
                  <div className="flex flex-wrap items-center gap-2">
                    <span className="chip bg-rose-50 text-rose-600 dark:bg-rose-950 dark:text-rose-300">{mismatchLabel[i.mismatchType] ?? i.mismatchType}</span>
                    {i.orderNumber && <Link to={`/orders/${i.orderNumber}`} className="font-mono text-sm text-brand-500">{i.orderNumber}</Link>}
                    <span className="font-mono text-xs text-ink-400">{shortId(i.paymentKey)}</span>
                  </div>
                  <div className="mt-3 grid grid-cols-2 gap-2 text-sm">
                    <Side title="우리 기록" status={i.internalStatus} amount={i.internalAmount} balance={i.internalBalance} />
                    <Side title="PG" status={i.pgStatus} amount={i.pgAmount} balance={i.pgBalance} />
                  </div>
                  {i.resolved ? (
                    <p className="mt-3 text-sm text-emerald-600 dark:text-emerald-400">조치 완료: {i.resolution}</p>
                  ) : (
                    <button className="btn-primary btn-sm mt-3" disabled={resolve.isPending} onClick={() => resolve.mutate(i.id)}>PG 기준으로 맞추기</button>
                  )}
                </li>
              ))}
            </ul>
          </>
        )}
      </div>
    </div>
  )
}

function Side({ title, status, amount, balance }: { title: string; status: string | null; amount: number | null; balance: number | null }) {
  return (
    <div className="rounded-2xl bg-white p-3 dark:bg-ink-800">
      <p className="text-xs text-ink-500">{title}</p>
      <p className="mt-0.5 font-semibold">{status ?? '없음'}</p>
      {amount != null && <p className="text-xs text-ink-500">금액 {won(amount)} · 잔액 {won(balance ?? 0)}</p>}
    </div>
  )
}

function WebhooksTab() {
  const hooks = useQuery({ queryKey: ['admin', 'webhooks'], queryFn: api.admin.webhooks, refetchInterval: 5000 })
  return (
    <div className="overflow-x-auto rounded-3xl border border-ink-100 dark:border-ink-900">
      <table className="w-full min-w-[640px] text-sm">
        <thead className="bg-ink-50 text-left text-ink-500 dark:bg-ink-900">
          <tr><Th>#</Th><Th>이벤트</Th><Th>주문번호</Th><Th>처리</Th><Th>메모</Th><Th>수신</Th></tr>
        </thead>
        <tbody className="divide-y divide-ink-100 dark:divide-ink-900">
          {hooks.data?.map((h) => (
            <tr key={h.id}>
              <Td>{h.id}</Td><Td>{h.eventType ?? '-'}</Td><Td className="font-mono">{h.orderId ?? '-'}</Td>
              <Td><StatusBadge status={h.status} raw /></Td><Td className="text-ink-500">{h.lastError ?? ''}</Td><Td className="text-ink-500">{dateTime(h.receivedAt)}</Td>
            </tr>
          ))}
        </tbody>
      </table>
      {hooks.data?.length === 0 && <p className="p-6 text-ink-500">받은 웹훅이 없어요. 토스페이먼츠 개발자센터에 웹훅 주소를 등록하면 여기에 쌓여요.</p>}
    </div>
  )
}

const Th = ({ children, className = '' }: { children: React.ReactNode; className?: string }) => <th className={`px-4 py-3 font-medium ${className}`}>{children}</th>
const Td = ({ children, className = '' }: { children: React.ReactNode; className?: string }) => <td className={`px-4 py-3 ${className}`}>{children}</td>
