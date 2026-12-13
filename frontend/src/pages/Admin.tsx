import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Link } from 'react-router'
import { useState } from 'react'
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
      <Title eyebrow="운영 콘솔" sub="결제 상태, 대사 결과, 웹훅 수신 내역을 봐요. 데모라 누구나 열 수 있어요." aside={<span className="text-[12px] text-ink-400">5초마다 새로고침</span>}>정합성 대시보드</Title>
      <div className="grid grid-cols-2 border-y border-ink-200 md:grid-cols-4">
        <Kpi label="결제 완료" value={s ? s.byStatus.DONE + s.byStatus.PARTIAL_CANCELED : undefined} />
        <Kpi label="확인 중 (결과 불명)" value={s ? s.byStatus.UNKNOWN + s.byStatus.IN_PROGRESS : undefined} tone="warn" />
        <Kpi label="미해결 대사 불일치" value={s?.unresolvedMismatches} tone="bad" />
        <Kpi label="수동 확인 필요" value={s?.manualReview} tone="bad" />
      </div>

      <div className="mt-10 flex gap-7 border-b border-ink-200">
        {tabs.map((t) => (
          <button key={t} onClick={() => setTab(t)}
            className={`-mb-px border-b-2 pb-2.5 text-[15px] font-semibold transition-colors ${tab === t ? 'border-ink-900 text-ink-900' : 'border-transparent text-ink-400 hover:text-ink-900'}`}>{t}</button>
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

function Kpi({ label, value, tone }: { label: string; value?: number; tone?: 'warn' | 'bad' }) {
  const color = value && tone === 'warn' ? 'text-amber-600' : value && tone === 'bad' ? 'text-accent' : 'text-ink-900'
  return (
    <div className="border-ink-200 py-5 pr-4 odd:border-r md:border-r md:px-5 md:first:pl-0 md:last:border-r-0 [&:nth-child(-n+2)]:border-b md:[&:nth-child(-n+2)]:border-b-0 even:pl-4">
      <p className="label">{label}</p>
      <p className={`mono mt-1 text-[32px] font-semibold leading-none ${color}`}>{value ?? '–'}</p>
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
      <div className="flex flex-wrap items-center gap-3">
        <div className="flex flex-wrap border border-ink-300">
          {filters.map((f, i) => (
            <button key={f.value} onClick={() => setFilter(f.value)}
              className={`px-3 py-1.5 text-[13px] font-medium ${i > 0 ? 'border-l border-ink-300' : ''} ${filter === f.value ? 'bg-ink-900 text-white' : 'text-ink-600 hover:bg-ink-50'}`}>{f.label}</button>
          ))}
        </div>
        <button className="btn-ghost btn-sm ml-auto" disabled={recover.isPending} onClick={() => recover.mutate()}>
          {recover.isPending ? <Spinner /> : '복구 지금 실행'}
        </button>
      </div>
      {recover.data && <p className="mt-2 text-[13px] text-ink-500">복구 대상 {recover.data.processed}건을 처리했어요.</p>}
      <div className="mt-4 overflow-x-auto">
        <table className="w-full min-w-[760px] text-[14px]">
          <thead className="border-y border-ink-900 text-left text-[12px] text-ink-500">
            <tr><Th>주문번호</Th><Th>상태</Th><Th className="text-right">금액</Th><Th className="text-right">잔액</Th><Th>복구 확인</Th><Th>갱신</Th></tr>
          </thead>
          <tbody className="divide-y divide-ink-200">
            {payments.data?.map((p) => (
              <tr key={p.orderNumber} className="hover:bg-ink-50">
                <Td><Link className="mono underline-offset-4 hover:underline" to={`/orders/${p.orderNumber}`}>{p.orderNumber}</Link></Td>
                <Td><span className="flex items-center gap-1.5"><StatusBadge status={p.status as PaymentStatus} />{p.manualReview && <span className="chip border-accent/40 text-accent">수동</span>}</span></Td>
                <Td className="text-right">{won(p.amount)}</Td>
                <Td className="text-right">{won(p.balanceAmount)}</Td>
                <Td className="text-ink-600">{p.checkCount > 0 ? <>{p.checkCount}회 · 다음 <span className="mono">{dateTime(p.nextCheckAt)}</span></> : '-'}</Td>
                <Td className="mono text-ink-500">{dateTime(p.updatedAt)}</Td>
              </tr>
            ))}
          </tbody>
        </table>
        {payments.isLoading && <div className="p-6"><Spinner /></div>}
        {payments.data?.length === 0 && <p className="border-b border-ink-200 py-10 text-center text-[14px] text-ink-500">해당하는 결제가 없어요.</p>}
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
    <div className="grid gap-8 md:grid-cols-[300px_1fr]">
      <div>
        <button className="btn-primary w-full" disabled={run.isPending} onClick={() => run.mutate()}>
          {run.isPending ? <Spinner /> : '오늘 거래 대사 실행'}
        </button>
        <p className="mt-2 text-[12px] text-ink-400">매일 새벽 4시(한국 시간)에 전날 거래를 자동으로 대사해요.</p>
        <ul className="mt-5 divide-y divide-ink-200 border-y border-ink-200">
          {runs.data?.map((r) => (
            <li key={r.id}>
              <button onClick={() => setSelected(r.id)}
                className={`w-full border-l-2 px-3 py-3 text-left transition-colors ${runId === r.id ? 'border-ink-900 bg-ink-50' : 'border-transparent hover:bg-ink-50'}`}>
                <div className="flex items-center justify-between text-[14px]"><span className="font-semibold">#{r.id} <span className="mono ml-1 font-normal text-ink-500">{r.targetDate}</span></span><StatusBadge status={r.status} raw /></div>
                <p className="mt-1 text-[12px] text-ink-500">PG {r.pgCount} · 우리 {r.internalCount} · 일치 {r.matchedCount} · <b className={r.mismatchCount ? 'text-accent' : ''}>불일치 {r.mismatchCount}</b></p>
                <p className="text-[12px] text-ink-400">{r.trigger === 'MANUAL' ? '수동' : '자동'} · <span className="mono">{dateTime(r.startedAt)}</span></p>
              </button>
            </li>
          ))}
        </ul>
        {runs.data?.length === 0 && <p className="mt-4 text-[13px] text-ink-500">아직 실행한 대사가 없어요.</p>}
      </div>
      <div>
        {runId == null ? <p className="py-10 text-[14px] text-ink-500">대사를 실행하면 결과가 여기에 나와요.</p> : (
          <>
            {items.data?.length === 0 && (
              <div className="border border-ink-200 py-12 text-center">
                <p className="mono text-[40px] font-semibold leading-none">0</p>
                <p className="mt-3 text-[14px] text-ink-500">PG와 우리 기록이 모두 일치해요.</p>
              </div>
            )}
            <ul className="space-y-4">
              {items.data?.map((i) => (
                <li key={i.id} className="border border-ink-200">
                  <div className="flex flex-wrap items-center gap-3 border-b border-ink-200 px-4 py-3">
                    <span className="chip border-accent/40 text-accent">{mismatchLabel[i.mismatchType] ?? i.mismatchType}</span>
                    {i.orderNumber && <Link to={`/orders/${i.orderNumber}`} className="mono underline-offset-4 hover:underline">{i.orderNumber}</Link>}
                    <span className="mono ml-auto text-ink-400">{shortId(i.paymentKey)}</span>
                  </div>
                  <div className="px-4"><table className="w-full text-[14px]">
                    <thead className="text-left text-[12px] text-ink-500">
                      <tr className="border-b border-ink-200"><Th>구분</Th><Th>상태</Th><Th className="text-right">금액</Th><Th className="text-right">잔액</Th></tr>
                    </thead>
                    <tbody className="divide-y divide-ink-200">
                      <Side title="우리 기록" status={i.internalStatus} amount={i.internalAmount} balance={i.internalBalance} />
                      <Side title="PG" status={i.pgStatus} amount={i.pgAmount} balance={i.pgBalance} />
                    </tbody>
                  </table></div>
                  <div className="border-t border-ink-200 px-4 py-3">
                    {i.resolved ? (
                      <p className="text-[14px] text-emerald-700">조치 완료: {i.resolution}</p>
                    ) : (
                      <button className="btn-primary btn-sm" disabled={resolve.isPending} onClick={() => resolve.mutate(i.id)}>PG 기준으로 맞추기</button>
                    )}
                  </div>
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
    <tr>
      <Td className="font-semibold">{title}</Td>
      <Td className="mono">{status ?? '없음'}</Td>
      <Td className="text-right">{amount != null ? won(amount) : '-'}</Td>
      <Td className="text-right">{amount != null ? won(balance ?? 0) : '-'}</Td>
    </tr>
  )
}

function WebhooksTab() {
  const hooks = useQuery({ queryKey: ['admin', 'webhooks'], queryFn: api.admin.webhooks, refetchInterval: 5000 })
  return (
    <div className="overflow-x-auto">
      <table className="w-full min-w-[680px] text-[14px]">
        <thead className="border-y border-ink-900 text-left text-[12px] text-ink-500">
          <tr><Th>#</Th><Th>이벤트</Th><Th>주문번호</Th><Th>처리</Th><Th>메모</Th><Th>수신</Th></tr>
        </thead>
        <tbody className="divide-y divide-ink-200">
          {hooks.data?.map((h) => (
            <tr key={h.id}>
              <Td className="mono">{h.id}</Td><Td className="mono">{h.eventType ?? '-'}</Td><Td className="mono">{h.orderId ?? '-'}</Td>
              <Td><StatusBadge status={h.status} raw /></Td><Td className="text-ink-500">{h.lastError ?? ''}</Td><Td className="mono text-ink-500">{dateTime(h.receivedAt)}</Td>
            </tr>
          ))}
        </tbody>
      </table>
      {hooks.data?.length === 0 && <p className="border-b border-ink-200 py-10 text-center text-[14px] text-ink-500">받은 웹훅이 없어요. 토스페이먼츠 개발자센터에 웹훅 주소를 등록하면 여기에 쌓여요.</p>}
    </div>
  )
}

const Th = ({ children, className = '' }: { children: React.ReactNode; className?: string }) => <th className={`px-4 py-2.5 font-medium first:pl-0 ${className}`}>{children}</th>
const Td = ({ children, className = '' }: { children: React.ReactNode; className?: string }) => <td className={`px-4 py-3 first:pl-0 ${className}`}>{children}</td>
