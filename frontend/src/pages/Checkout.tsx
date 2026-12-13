import { useQuery } from '@tanstack/react-query'
import { useNavigate, useParams } from 'react-router'
import { useEffect, useRef, useState } from 'react'
import { loadTossPayments, type TossPaymentsWidgets } from '@tosspayments/tosspayments-sdk'
import { FlaskConical } from 'lucide-react'
import { api } from '../api/client'
import type { DemoScenario } from '../api/types'
import { ErrorBox, Page, Spinner, Title } from '../components/Section'
import { customerKey } from '../lib/customer'
import { won } from '../lib/format'

const scenarios: { value: DemoScenario; title: string; body: string }[] = [
  { value: 'NONE', title: '정상 결제', body: '아무 장애 없이 승인돼요.' },
  { value: 'TIMEOUT_AFTER_APPROVAL', title: '승인 후 응답 끊김', body: 'PG는 승인했지만 우리 서버가 응답을 못 받아요. 결과 불명에서 복구돼요.' },
  { value: 'TIMEOUT_BEFORE_PG', title: 'PG 도달 전 끊김', body: '요청이 PG에 닿기 전에 끊겨요. 같은 멱등키로 다시 승인해요.' },
]

export const tamperKey = (orderNumber: string) => `zerodiff.tamper.${orderNumber}`

export default function Checkout() {
  const { orderNumber = '' } = useParams()
  const navigate = useNavigate()
  const config = useQuery({ queryKey: ['config'], queryFn: api.config, staleTime: Infinity })
  const order = useQuery({ queryKey: ['order', orderNumber], queryFn: () => api.order(orderNumber) })
  const [scenario, setScenario] = useState<DemoScenario>('NONE')
  const [tamper, setTamper] = useState(false)
  const [widgets, setWidgets] = useState<TossPaymentsWidgets | null>(null)
  const [ready, setReady] = useState(false)
  const [paying, setPaying] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const rendered = useRef(false)

  const isToss = config.data?.pgMode === 'toss'
  const amount = order.data?.totalAmount ?? 0

  useEffect(() => {
    if (!isToss || !config.data || !order.data || rendered.current) return
    rendered.current = true
    ;(async () => {
      try {
        const toss = await loadTossPayments(config.data.tossClientKey)
        const w = toss.widgets({ customerKey: customerKey() })
        await w.setAmount({ currency: 'KRW', value: order.data.totalAmount })
        await Promise.all([
          w.renderPaymentMethods({ selector: '#payment-method', variantKey: 'DEFAULT' }),
          w.renderAgreement({ selector: '#agreement', variantKey: 'AGREEMENT' }),
        ])
        setWidgets(w)
        setReady(true)
      } catch (e) {
        setError(e instanceof Error ? e.message : '결제위젯을 불러오지 못했어요.')
      }
    })()
  }, [isToss, config.data, order.data])

  const canSimulate = isToss && config.data?.simulatorAvailable === true

  const pay = async (useSimulator = false) => {
    if (!order.data) return
    setPaying(true)
    setError(null)
    try {
      await api.setScenario(orderNumber, scenario)
      if (tamper) sessionStorage.setItem(tamperKey(orderNumber), '1')
      else sessionStorage.removeItem(tamperKey(orderNumber))

      if (useSimulator) {
        // 결제창 인증만 모의 PG가 대신한다. 승인부터는 토스 결제와 같은 서버 코드를 탄다.
        const { paymentKey } = await api.simAuthenticate(orderNumber, amount)
        navigate(`/payments/success?paymentKey=${paymentKey}&orderId=${orderNumber}&amount=${amount}`)
      } else if (isToss && widgets) {
        await widgets.requestPayment({
          orderId: orderNumber,
          orderName: order.data.orderName,
          successUrl: `${location.origin}/payments/success`,
          failUrl: `${location.origin}/payments/fail`,
        })
      } else {
        const { paymentKey } = await api.fakeAuthenticate(orderNumber, amount)
        navigate(`/payments/success?paymentKey=${paymentKey}&orderId=${orderNumber}&amount=${amount}`)
      }
    } catch (e) {
      setError(e instanceof Error ? e.message : '결제를 시작하지 못했어요.')
      setPaying(false)
    }
  }

  if (order.error) return <Page narrow><ErrorBox error={order.error} /></Page>
  if (!order.data || !config.data) return <Page narrow><Spinner /></Page>
  if (order.data.status !== 'CREATED') {
    return (
      <Page narrow>
        <Title sub="이미 결제가 진행된 주문이에요.">결제할 수 없는 주문</Title>
        <button className="btn-primary" onClick={() => navigate(`/orders/${orderNumber}`)}>주문 보기</button>
      </Page>
    )
  }

  return (
    <Page narrow>
      <Title eyebrow="결제하기">{order.data.orderName}</Title>

      <div className="card p-5">
        {order.data.items.map((i) => (
          <div key={i.productId} className="flex justify-between py-1.5 text-[15px]">
            <span className="text-ink-600 dark:text-ink-300">{i.productName} × {i.quantity}</span>
            <span>{won(i.unitPrice * i.quantity)}</span>
          </div>
        ))}
        <div className="mt-3 flex justify-between border-t border-ink-200 pt-4 text-lg font-bold dark:border-ink-800">
          <span>결제 금액</span><span>{won(amount)}</span>
        </div>
      </div>

      <div className="mt-6 rounded-3xl border-2 border-dashed border-amber-300 p-5 dark:border-amber-700">
        <p className="flex items-center gap-2 font-bold"><FlaskConical size={18} className="text-amber-500" /> 장애 재현 (데모)</p>
        <p className="mt-1 text-sm text-ink-500">결제 승인 도중 일어날 수 있는 상황을 골라보세요.</p>
        <div className="mt-4 grid gap-2">
          {scenarios.map((s) => (
            <label key={s.value} className={`flex cursor-pointer gap-3 rounded-2xl p-3.5 transition ${scenario === s.value ? 'bg-amber-50 ring-2 ring-amber-400 dark:bg-amber-950/40' : 'bg-ink-50 dark:bg-ink-900'}`}>
              <input type="radio" name="scenario" className="mt-1 accent-amber-500" checked={scenario === s.value} onChange={() => setScenario(s.value)} />
              <span>
                <span className="block font-semibold">{s.title}</span>
                <span className="block text-sm text-ink-500">{s.body}</span>
              </span>
            </label>
          ))}
          <label className="flex cursor-pointer items-center gap-3 rounded-2xl bg-ink-50 p-3.5 dark:bg-ink-900">
            <input type="checkbox" className="accent-rose-500" checked={tamper} onChange={(e) => setTamper(e.target.checked)} />
            <span>
              <span className="block font-semibold">금액 위변조 시도</span>
              <span className="block text-sm text-ink-500">승인 요청 금액을 1,000원 낮춰 보내요. 서버가 PG 호출 전에 막아요.</span>
            </span>
          </label>
        </div>
      </div>

      {isToss ? (
        <div className="mt-6 overflow-hidden rounded-3xl bg-white dark:bg-white">
          <div id="payment-method" />
          <div id="agreement" />
          {!ready && !error && <div className="flex items-center gap-3 p-6 text-ink-500"><Spinner /> 결제위젯을 불러오는 중</div>}
        </div>
      ) : (
        <p className="mt-6 card p-5 text-sm text-ink-500">지금은 가짜 PG 모드예요. 결제창 없이 바로 승인 단계로 넘어가요.</p>
      )}

      {error && <p className="mt-4 text-sm text-rose-500">{error}</p>}
      <button className="btn-primary mt-6 h-14 w-full text-lg" disabled={paying || (isToss && !ready)} onClick={() => pay()}>
        {paying ? <Spinner /> : `${won(amount)} 결제하기`}
      </button>
      {isToss && <p className="mt-3 text-center text-xs text-ink-400">토스페이먼츠 테스트 환경이라 실제로 돈이 나가지 않아요.</p>}
      {canSimulate && (
        <div className="mt-6 rounded-3xl bg-ink-50 p-5 text-center dark:bg-ink-900">
          <p className="text-sm text-ink-500">카드사 본인인증 화면 없이 바로 확인하고 싶다면</p>
          <button className="btn mt-3 h-12 w-full bg-white text-brand-600 ring-1 ring-ink-200 hover:bg-brand-50 dark:bg-ink-800 dark:text-brand-300 dark:ring-ink-700" disabled={paying} onClick={() => pay(true)}>
            결제창 없이 빠르게 체험하기
          </button>
          <p className="mt-2 text-xs text-ink-400">결제창 인증만 모의 PG가 대신하고, 승인·복구·환불·대사는 같은 서버 코드로 처리돼요.</p>
        </div>
      )}
    </Page>
  )
}
