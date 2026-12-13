import { useQuery } from '@tanstack/react-query'
import { Link, useSearchParams } from 'react-router'
import { useEffect, useRef, useState } from 'react'
import { CheckCircle2, CircleAlert, Clock3, Zap } from 'lucide-react'
import { api, ApiError } from '../api/client'
import type { Payment } from '../api/types'
import { Page, Spinner } from '../components/Section'
import Timeline from '../components/Timeline'
import { confirmIdempotencyKey } from '../lib/customer'
import { won } from '../lib/format'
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

  return (
    <Page narrow>
      <div className="flex flex-col items-center text-center">
        {state.kind === 'confirming' && <><Spinner className="size-12 text-brand-500" /><h1 className="mt-6 text-2xl font-bold">결제를 승인하고 있어요</h1></>}
        {state.kind === 'error' && (
          <>
            <CircleAlert className="size-14 text-rose-500" />
            <h1 className="mt-5 text-2xl font-bold">{state.code === 'AMOUNT_MISMATCH' ? '금액 위변조를 막았어요' : '결제가 승인되지 않았어요'}</h1>
            <p className="mt-2 text-ink-500">{state.message}</p>
            {state.code === 'AMOUNT_MISMATCH' && <p className="mt-1 text-sm text-ink-400">{won(sentAmount)}로 승인 요청했지만 주문 금액은 {won(amount)}예요. PG는 호출하지 않았어요.</p>}
          </>
        )}
        {state.kind !== 'confirming' && state.kind !== 'error' && (
          status === 'UNKNOWN' || status === 'IN_PROGRESS' ? (
            <>
              <Clock3 className="size-14 animate-pulse text-amber-500" />
              <h1 className="mt-5 text-2xl font-bold">결제 결과를 확인하고 있어요</h1>
              <p className="mt-2 text-ink-500">PG 응답이 끊겼어요. 돈이 두 번 나가지 않도록 PG에 직접 물어보고 확정할게요.</p>
            </>
          ) : status === 'DONE' ? (
            <>
              <CheckCircle2 className="size-14 text-emerald-500" />
              <h1 className="mt-5 text-2xl font-bold">{won(detail.data!.payment.amount)} 결제했어요</h1>
              {state.kind === 'done' && state.replayed && <p className="mt-2 chip bg-brand-50 text-brand-600">같은 요청이라 저장된 결과를 돌려받았어요</p>}
            </>
          ) : status === 'ABORTED' ? (
            <><CircleAlert className="size-14 text-rose-500" /><h1 className="mt-5 text-2xl font-bold">결제가 취소 처리됐어요</h1></>
          ) : <Spinner className="size-10" />
        )}
      </div>

      {status === 'DONE' && <DoubleSubmitDemo orderId={orderId} paymentKey={paymentKey} amount={amount} />}

      {detail.data && (
        <div className="card mt-8 p-6">
          <p className="mb-5 font-bold">결제 기록</p>
          <Timeline events={detail.data.events} />
        </div>
      )}

      <div className="mt-8 grid grid-cols-2 gap-3">
        <Link to="/" className="btn-ghost">쇼핑 계속하기</Link>
        <Link to={`/orders/${orderId}`} className="btn-primary">주문 보기</Link>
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
    <div className="card mt-8 p-6">
      <p className="flex items-center gap-2 font-bold"><Zap size={18} className="text-brand-500" /> 중복 결제 시도해보기</p>
      <p className="mt-1 text-sm text-ink-500">결제 승인 요청을 동시에 5번 더 보내요. 서버는 PG를 다시 부르지 않고 지금 상태만 알려줘요.</p>
      <button className="btn-ghost btn-sm mt-4" disabled={busy} onClick={fire}>{busy ? <Spinner className="size-4" /> : '동시에 5번 보내기'}</button>
      {results && (
        <ul className="mt-4 grid grid-cols-5 gap-2 text-center text-xs">
          {results.map((r, i) => <li key={i} className="rounded-xl bg-white p-2 font-mono dark:bg-ink-800">{r}</li>)}
        </ul>
      )}
      {results && <p className="mt-3 text-sm text-ink-500">주문 기록에 "중복 승인 차단"이 남아요. 결제는 여전히 한 건이에요.</p>}
    </div>
  )
}
