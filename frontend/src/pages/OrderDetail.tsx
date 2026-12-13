import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Link, useParams } from 'react-router'
import { useState } from 'react'
import { api } from '../api/client'
import { ErrorBox, Heading, Page, Spinner, Title } from '../components/Section'
import StatusBadge from '../components/StatusBadge'
import Timeline from '../components/Timeline'
import { dateTime, won } from '../lib/format'

export default function OrderDetail() {
  const { orderNumber = '' } = useParams()
  const qc = useQueryClient()
  const order = useQuery({ queryKey: ['order', orderNumber], queryFn: () => api.order(orderNumber) })
  const detail = useQuery({
    queryKey: ['payment', orderNumber],
    queryFn: () => api.paymentDetail(orderNumber),
    retry: false,
    refetchInterval: (q) => (q.state.data?.payment.status === 'UNKNOWN' ? 2000 : false),
  })
  const refresh = () => {
    qc.invalidateQueries({ queryKey: ['order', orderNumber] })
    qc.invalidateQueries({ queryKey: ['payment', orderNumber] })
  }

  if (order.error) return <Page narrow><ErrorBox error={order.error} /></Page>
  if (!order.data) return <Page narrow><Spinner /></Page>
  const payment = detail.data?.payment
  const cancelable = payment && (payment.status === 'DONE' || payment.status === 'PARTIAL_CANCELED')

  return (
    <Page narrow>
      <p className="mb-5 text-[13px] text-ink-500"><Link to="/orders" className="hover:text-ink-900">주문 내역</Link> <span className="mx-1.5 text-ink-300">/</span> 주문 상세</p>
      <Title eyebrow={<span className="mono normal-case tracking-normal">{orderNumber}</span>}>{order.data.orderName}</Title>

      <div className="grid grid-cols-2 border border-ink-200 md:grid-cols-4">
        <Stat label="주문 상태"><StatusBadge status={order.data.status} /></Stat>
        <Stat label="결제 상태">{payment ? <StatusBadge status={payment.status} /> : '-'}</Stat>
        <Stat label="결제 금액">{won(order.data.totalAmount)}</Stat>
        <Stat label="환불 가능 잔액">{payment ? won(payment.balanceAmount) : '-'}</Stat>
      </div>

      {payment?.manualReview && <p className="mt-4 border-l-2 border-accent bg-ink-50 px-4 py-3 text-[14px]">자동으로 맞출 수 없어 운영자 확인이 필요한 결제예요.</p>}

      {cancelable && <RefundForm orderNumber={orderNumber} balance={payment.balanceAmount} onDone={refresh} />}
      {cancelable && <PgSideCancelDemo orderNumber={orderNumber} onDone={refresh} />}

      {detail.data && detail.data.cancels.length > 0 && (
        <section className="mt-10">
          <Heading>환불 내역</Heading>
          <ul className="divide-y divide-ink-200 border-b border-ink-200">
            {detail.data.cancels.map((c, i) => (
              <li key={i} className="grid grid-cols-[1fr_auto] items-center gap-x-4 py-3 text-[14px]">
                <span>{c.reason}<span className="mono ml-3 text-ink-400">{dateTime(c.createdAt)}</span></span>
                <span className="flex items-center gap-3 font-semibold">{won(c.amount)} <StatusBadge status={c.status} raw /></span>
              </li>
            ))}
          </ul>
        </section>
      )}

      {detail.data && (
        <section className="mt-10">
          <Heading aside={<span className="text-[12px] text-ink-400">시간순</span>}>결제 기록</Heading>
          <Timeline events={detail.data.events} />
        </section>
      )}
    </Page>
  )
}

function Stat({ label, children }: { label: string; children: React.ReactNode }) {
  return (
    <div className="border-ink-200 p-4 odd:border-r md:border-r md:last:border-r-0 [&:nth-child(-n+2)]:border-b md:[&:nth-child(-n+2)]:border-b-0">
      <p className="label">{label}</p>
      <div className="mt-1.5 text-[17px] font-bold">{children}</div>
    </div>
  )
}

function RefundForm({ orderNumber, balance, onDone }: { orderNumber: string; balance: number; onDone: () => void }) {
  const [amount, setAmount] = useState('')
  const [key, setKey] = useState(() => crypto.randomUUID())
  const refund = useMutation({
    mutationFn: () => api.cancel(key, orderNumber, { amount: amount ? Number(amount) : undefined, reason: amount ? '부분 환불' : '전액 환불' }),
    onSuccess: () => { setAmount(''); setKey(crypto.randomUUID()); onDone() },
  })
  return (
    <section className="mt-10">
      <Heading>환불하기</Heading>
      <p className="text-[14px] text-ink-500">금액을 비우면 남은 {won(balance)}을 모두 환불해요. 여러 번 나눠 환불할 수 있어요.</p>
      <div className="mt-3 flex gap-2">
        <input className="input" inputMode="numeric" placeholder={`최대 ${balance.toLocaleString()}`} value={amount}
          onChange={(e) => setAmount(e.target.value.replace(/[^0-9]/g, ''))} />
        <button className="btn-primary shrink-0 px-7" disabled={refund.isPending} onClick={() => refund.mutate()}>
          {refund.isPending ? <Spinner /> : '환불'}
        </button>
      </div>
      {refund.error && <p className="mt-2 text-[13px] text-accent">{refund.error.message}</p>}
    </section>
  )
}

function PgSideCancelDemo({ orderNumber, onDone }: { orderNumber: string; onDone: () => void }) {
  const [msg, setMsg] = useState<string | null>(null)
  const run = useMutation({
    mutationFn: () => api.pgSideCancel(orderNumber),
    onSuccess: (r) => { setMsg(`PG 상태는 ${r.pgStatus}, 잔액 ${won(r.pgBalance)}이 됐어요. 우리 기록은 그대로예요. 운영 콘솔에서 대사를 돌려보세요.`); onDone() },
  })
  return (
    <div className="mt-4 border border-dashed border-ink-400 p-5">
      <p className="flex items-center gap-2 text-[14px] font-semibold">PG에서만 취소하기 <span className="chip border-amber-600/40 bg-amber-50 text-amber-800">데모</span></p>
      <p className="mt-1 text-[13px] text-ink-500">가맹점 관리자 화면에서 직접 환불했고 웹훅도 못 받은 상황이에요. 대사가 이 차이를 잡아내요.</p>
      <button className="btn-ghost btn-sm mt-3" disabled={run.isPending} onClick={() => run.mutate()}>PG에서만 전액 취소</button>
      {msg && <p className="mt-3 text-[13px] text-ink-700">{msg} <Link className="font-semibold underline underline-offset-4" to="/admin">운영 콘솔로</Link></p>}
      {run.error && <p className="mt-2 text-[13px] text-accent">{run.error.message}</p>}
    </div>
  )
}
