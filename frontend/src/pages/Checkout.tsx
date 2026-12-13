import { useQuery } from '@tanstack/react-query'
import { useNavigate, useParams } from 'react-router'
import { useEffect, useRef, useState } from 'react'
import { loadTossPayments, type TossPaymentsWidgets } from '@tosspayments/tosspayments-sdk'
import { api } from '../api/client'
import type { DemoScenario } from '../api/types'
import { ErrorBox, Heading, Page, Row, Spinner, Steps, Title } from '../components/Section'
import { customerKey } from '../lib/customer'
import { won } from '../lib/format'

const scenarios: { value: DemoScenario; title: string; body: string }[] = [
  { value: 'NONE', title: '정상 결제', body: '장애 없이 승인돼요.' },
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
    <Page>
      <Steps current={1} />
      <Title eyebrow={<span className="mono normal-case tracking-normal">{orderNumber}</span>}>주문·결제</Title>

      <div className="grid gap-10 md:grid-cols-[1fr_360px]">
        <div className="space-y-10">
          <section>
            <Heading aside={<span className="chip border-amber-600/40 bg-amber-50 text-amber-800">데모</span>}>장애 재현</Heading>
            <p className="mb-3 text-[13px] text-ink-500">결제 승인 도중 생길 수 있는 상황을 골라 그대로 재현해요.</p>
            <div className="divide-y divide-ink-200 border border-ink-200">
              {scenarios.map((s) => (
                <label key={s.value} className={`flex cursor-pointer gap-3 px-4 py-3.5 transition-colors ${scenario === s.value ? 'bg-ink-50' : 'hover:bg-ink-50/60'}`}>
                  <input type="radio" name="scenario" className="mt-1 accent-ink-900" checked={scenario === s.value} onChange={() => setScenario(s.value)} />
                  <span className="min-w-0 flex-1">
                    <span className="flex flex-wrap items-center gap-2 text-[14px] font-semibold">{s.title}<span className="mono text-[11px] font-normal text-ink-400">{s.value}</span></span>
                    <span className="mt-0.5 block text-[13px] text-ink-500">{s.body}</span>
                  </span>
                </label>
              ))}
              <label className={`flex cursor-pointer gap-3 px-4 py-3.5 transition-colors ${tamper ? 'bg-ink-50' : 'hover:bg-ink-50/60'}`}>
                <input type="checkbox" className="mt-1 accent-ink-900" checked={tamper} onChange={(e) => setTamper(e.target.checked)} />
                <span>
                  <span className="block text-[14px] font-semibold">금액 위변조 시도</span>
                  <span className="mt-0.5 block text-[13px] text-ink-500">승인 요청 금액을 1,000원 낮춰 보내요. 서버가 PG를 부르기 전에 막아요.</span>
                </span>
              </label>
            </div>
          </section>

          <section>
            <Heading>결제 수단</Heading>
            {isToss ? (
              <div className="border border-ink-200 bg-white">
                <div id="payment-method" />
                <div id="agreement" />
                {!ready && !error && <div className="flex items-center gap-3 p-6 text-[14px] text-ink-500"><Spinner /> 결제위젯을 불러오는 중</div>}
              </div>
            ) : (
              <p className="border border-ink-200 p-5 text-[14px] text-ink-500">지금은 가짜 PG 모드예요. 결제창 없이 바로 승인 단계로 넘어가요.</p>
            )}
          </section>
        </div>

        <aside className="h-fit md:sticky md:top-24">
          <div className="border border-ink-900 p-5">
            <p className="mb-3 text-[15px] font-bold">주문 상품</p>
            <ul className="divide-y divide-ink-200 border-y border-ink-200">
              {order.data.items.map((i) => (
                <li key={i.productId} className="flex justify-between gap-3 py-2.5 text-[14px]">
                  <span className="min-w-0 text-ink-700">{i.productName} <span className="text-ink-400">× {i.quantity}</span></span>
                  <span className="shrink-0">{won(i.unitPrice * i.quantity)}</span>
                </li>
              ))}
            </ul>
            <div className="mt-2">
              <Row label="상품 금액">{won(amount)}</Row>
              <Row label="배송비">0원</Row>
            </div>
            <div className="mt-1 border-t border-ink-900 pt-2"><Row label="최종 결제 금액" strong>{won(amount)}</Row></div>
            {error && <p className="mt-3 text-[13px] text-accent">{error}</p>}
            <button className="btn-primary mt-4 h-14 w-full text-[16px]" disabled={paying || (isToss && !ready)} onClick={() => pay()}>
              {paying ? <Spinner /> : `${won(amount)} 결제하기`}
            </button>
            {isToss && <p className="mt-2.5 text-center text-[12px] text-ink-400">토스페이먼츠 테스트 환경이라 실제로 돈이 나가지 않아요.</p>}
          </div>
          {canSimulate && (
            <div className="mt-3 border border-ink-200 p-5">
              <p className="text-[14px] font-semibold">카드사 인증 없이 확인하기</p>
              <p className="mt-1 text-[13px] leading-relaxed text-ink-500">결제창 인증만 모의 PG가 대신하고, 승인·복구·환불·대사는 같은 서버 코드로 처리돼요.</p>
              <button className="btn-ghost mt-3 w-full" disabled={paying} onClick={() => pay(true)}>
                결제창 없이 빠르게 체험하기
              </button>
            </div>
          )}
        </aside>
      </div>
    </Page>
  )
}
