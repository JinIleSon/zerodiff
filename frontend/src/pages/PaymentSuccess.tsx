import { useQuery } from '@tanstack/react-query'
import { Link, useSearchParams } from 'react-router'
import { useEffect, useRef, useState } from 'react'
import { api, ApiError } from '../api/client'
import type { Payment } from '../api/types'
import { Heading, Page, Row, Spinner, Steps } from '../components/Section'
import StatusBadge from '../components/StatusBadge'
import Timeline from '../components/Timeline'
import { confirmIdempotencyKey } from '../lib/customer'
import { dateTime, shortId, won } from '../lib/format'
import { tamperKey } from './Checkout'

type State =
  | { kind: 'confirming' }
  | { kind: 'done'; payment: Payment; replayed: boolean }
  | { kind: 'unknown'; payment: Payment }
  | { kind: 'error'; code: string; message: string }

export default function PaymentSuccess() {
  const [params] = useSearchParams()
  const orderId = params.get('orderId') ?? ''
  const paymentKey = params.get('paymentKey') ?? ''
  const amount = Number(params.get('amount'))
  const [state, setState] = useState<State>({ kind: 'confirming' })
  const started = useRef(false)

  const sentAmount = sessionStorage.getItem(tamperKey(orderId)) ? amount - 1000 : amount

  useEffect(() => {
    if (started.current) return
    started.current = true
    // 새로고침해도 같은 멱등키로 보낸다. 서버는 저장된 응답을 그대로 돌려준다.
    api.confirm(confirmIdempotencyKey(orderId), { paymentKey, orderId, amount: sentAmount })
      .then((r) => setState(r.status === 202 ? { kind: 'unknown', payment: r.data } : { kind: 'done', payment: r.data, replayed: r.replayed }))
      .catch((e) => setState({ kind: 'error', code: e instanceof ApiError ? e.code : 'ERROR', message: e.message }))
  }, [orderId, paymentKey, sentAmount])

  // 결과 불명이면 서버가 PG를 조회해 확정할 때까지 상태를 폴링한다.
  const detail = useQuery({
    queryKey: ['payment', orderId],
    queryFn: () => api.paymentDetail(orderId),
    enabled: state.kind !== 'confirming',
    refetchInterval: (q) => (q.state.data?.payment.status === 'UNKNOWN' || q.state.data?.payment.status === 'IN_PROGRESS' ? 2000 : false),
  })
  const status = detail.data?.payment.status

  const p = detail.data?.payment
  const pending = status === 'UNKNOWN' || status === 'IN_PROGRESS'
  const heading =
    state.kind === 'confirming' ? '결제를 승인하고 있어요'
    : state.kind === 'error' ? (state.code === 'AMOUNT_MISMATCH' ? '금액 위변조를 막았어요' : '결제가 승인되지 않았어요')
    : pending ? '결제 결과를 확인하고 있어요'
    : status === 'DONE' ? `${won(p!.amount)} 결제했어요`
    : status === 'ABORTED' ? '결제가 실패로 확정됐어요'
    : '결제 상태를 불러오는 중'

  return (
    <Page narrow>
      <Steps current={2} />
      <div className="border-b-2 border-ink-900 pb-5">
        <div className="mb-3 flex items-center gap-2">
          {state.kind === 'confirming' && <Spinner />}
          {state.kind === 'error' && <span className="chip border-accent/40 text-accent">{state.code}</span>}
          {status && state.kind !== 'error' && <StatusBadge status={status} />}
          {pending && <Spinner className="text-amber-600" />}
        </div>
        <h1 className="text-[26px] font-bold tracking-[-0.03em] md:text-[30px]">{heading}</h1>
        {state.kind === 'error' && <p className="mt-2 text-[15px] text-ink-600">{state.message}</p>}
        {state.kind === 'error' && state.code === 'AMOUNT_MISMATCH' && (
          <p className="mt-1 text-[14px] text-ink-500">{won(sentAmount)}로 승인을 요청했지만 주문 금액은 {won(amount)}예요. PG는 호출하지 않았어요.</p>
        )}
        {pending && <p className="mt-2 text-[15px] text-ink-600">PG 응답이 끊겼어요. 돈이 두 번 나가지 않도록 PG에 직접 물어보고 결과를 확정할게요.</p>}
        {state.kind === 'done' && state.replayed && <p className="mt-2 text-[14px] text-ink-500">같은 요청이라 저장해 둔 결과를 그대로 돌려받았어요.</p>}
      </div>

      {p && (
        <dl className="divide-y divide-ink-200 border-b border-ink-200">
          <Row label="주문번호"><span className="mono">{orderId}</span></Row>
          <Row label="결제 금액">{won(p.amount)}</Row>
          {p.method && <Row label="결제 수단">{p.method}</Row>}
          <Row label="결제 키"><span className="mono">{shortId(p.paymentKey)}</span></Row>
          {p.approvedAt && <Row label="승인 시각"><span className="mono">{dateTime(p.approvedAt)}</span></Row>}
        </dl>
      )}

      {status === 'DONE' && <DoubleSubmitDemo orderId={orderId} paymentKey={paymentKey} amount={amount} />}

      {detail.data && (
        <section className="mt-10">
          <Heading aside={<span className="text-[12px] text-ink-400">시간순</span>}>결제 기록</Heading>
          <Timeline events={detail.data.events} />
        </section>
      )}

      <div className="mt-10 grid grid-cols-2 gap-2">
        <Link to="/" className="btn-ghost">쇼핑 계속하기</Link>
        <Link to={`/orders/${orderId}`} className="btn-primary">주문 상세 보기</Link>
      </div>
    </Page>
  )
}

/** 결제가 끝난 뒤 승인 요청을 서로 다른 멱등키로 5번 동시에 보내본다. PG 승인은 추가로 일어나지 않는다. */
function DoubleSubmitDemo({ orderId, paymentKey, amount }: { orderId: string; paymentKey: string; amount: number }) {
  const [results, setResults] = useState<string[] | null>(null)
  const [busy, setBusy] = useState(false)

  const fire = async () => {
    setBusy(true)
    const settled = await Promise.allSettled(
      Array.from({ length: 5 }, () => api.confirm(crypto.randomUUID(), { paymentKey, orderId, amount })),
    )
    setResults(settled.map((s) => (s.status === 'fulfilled' ? `${s.value.status} ${s.value.data.status}` : `${(s.reason as ApiError).status} ${(s.reason as ApiError).code}`)))
    setBusy(false)
  }

  return (
    <section className="mt-10">
      <Heading aside={<span className="chip border-amber-600/40 bg-amber-50 text-amber-800">데모</span>}>중복 결제 시도</Heading>
      <div className="flex flex-wrap items-center justify-between gap-3">
        <p className="text-[14px] text-ink-500">승인 요청을 동시에 5번 더 보내요. 서버는 PG를 다시 부르지 않고 지금 상태만 알려줘요.</p>
        <button className="btn-ghost btn-sm" disabled={busy} onClick={fire}>{busy ? <Spinner /> : '동시에 5번 보내기'}</button>
      </div>
      {results && (
        <>
          <ul className="mt-4 grid grid-cols-5 divide-x divide-ink-200 border border-ink-200 text-center">
            {results.map((r, i) => (
              <li key={i} className="px-1 py-3">
                <p className="mono text-[10px] text-ink-400">#{i + 1}</p>
                <p className="mono mt-1 font-semibold">{r}</p>
              </li>
            ))}
          </ul>
          <p className="mt-3 text-[13px] text-ink-500">결제 기록에 "중복 승인 차단"이 남고, 결제는 여전히 한 건이에요.</p>
        </>
      )}
    </section>
  )
}
