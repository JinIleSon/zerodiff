import { Link } from 'react-router'
import { Page, Title } from '../components/Section'

const steps = [
  { tag: 'TX 1', title: '승인 시작 선점', body: 'READY → IN_PROGRESS 조건부 UPDATE. 1행이 바뀐 요청만 PG를 부르고, 나머지는 기다리거나 현재 상태를 받아요.' },
  { tag: 'PG', title: '토스페이먼츠 승인 호출', body: 'DB 트랜잭션 밖에서 호출해요. PG 멱등키는 주문번호로 고정해서 재시도해도 승인은 한 번이에요.' },
  { tag: 'TX 2', title: '결과 반영', body: '성공이면 DONE, 명확한 거절이면 ABORTED. 타임아웃·5xx처럼 모르는 경우는 UNKNOWN으로 두고 202를 돌려줘요.' },
]

const states = [['READY', '결제 시작 전'], ['IN_PROGRESS', 'PG 호출 중'], ['UNKNOWN', '결과 불명 → 복구'], ['DONE / ABORTED', '확정']]

const cases = [
  { q: '결제 버튼을 두 번 누르면?', a: 'Idempotency-Key 헤더로 같은 요청을 알아보고 저장된 응답을 그대로 돌려줘요. 키가 달라도 조건부 상태 전이 때문에 PG 승인은 한 번이에요.' },
  { q: 'PG는 승인했는데 응답이 끊기면?', a: '실패로 처리하지 않아요. UNKNOWN으로 두고 복구 스케줄러가 주문번호로 PG를 조회해 DONE으로 확정해요.' },
  { q: '요청이 PG에 닿기 전에 끊기면?', a: '조회하면 아직 IN_PROGRESS예요. 같은 PG 멱등키로 승인을 다시 요청해요. 지수 백오프로 최대 8번 확인하고, 그래도 모르면 수동 확인으로 넘겨요.' },
  { q: '부분 환불 요청이 동시에 몰리면?', a: '잔액을 조건부 UPDATE로 먼저 예약해요. 잔액이 모자란 요청은 PG를 부르기 전에 거절돼서 초과 환불이 없어요.' },
  { q: '웹훅이 위조되거나 순서가 바뀌면?', a: '본문을 믿지 않고 paymentKey로 PG를 다시 조회해 그 상태로 맞춰요. 같은 본문은 해시로 한 번만 처리해요.' },
  { q: '그래도 어긋난 결제는?', a: '매일 새벽 4시에 PG 거래내역과 우리 결제를 대사해요. 상태·금액·잔액이 다르면 기록하고, 운영자가 PG 기준으로 맞춰요.' },
]

export default function How() {
  return (
    <Page>
      <Title eyebrow="작동 원리" sub="결제는 네트워크 한가운데서 일어나요. Zerodiff는 '모르는 상태'를 실패로 착각하지 않는 데서 시작해요.">
        돈이 어긋나지 않게 하는 방법
      </Title>

      <div className="grid gap-8 md:grid-cols-3 md:gap-6">
        {steps.map((s, i) => (
          <div key={s.tag} className="border-t-2 border-ink-900 pt-4">
            <p className="mono text-ink-400">{String(i + 1).padStart(2, '0')} · {s.tag}</p>
            <p className="mt-2 text-[18px] font-bold">{s.title}</p>
            <p className="mt-1.5 text-[14px] leading-relaxed text-ink-600">{s.body}</p>
          </div>
        ))}
      </div>

      <div className="mt-12 grid grid-cols-2 border border-ink-200 md:grid-cols-4">
        {states.map(([s, d], i) => (
          <div key={s} className={`p-4 ${i % 2 === 1 ? 'border-l border-ink-200' : ''} ${i >= 2 ? 'border-t border-ink-200 md:border-t-0' : ''} ${i === 2 ? 'md:border-l' : ''}`}>
            <p className="mono font-semibold">{s}</p>
            <p className="mt-1 text-[13px] text-ink-500">{d}</p>
          </div>
        ))}
      </div>

      <h2 className="mt-16 border-b-2 border-ink-900 pb-3 text-[22px] font-bold tracking-[-0.03em]">이럴 땐 이렇게</h2>
      <div className="divide-y divide-ink-200 border-b border-ink-200">
        {cases.map((c, i) => (
          <details key={c.q} className="group py-5">
            <summary className="flex cursor-pointer list-none items-center gap-4 text-[17px] font-semibold">
              <span className="mono w-6 text-ink-400">{String(i + 1).padStart(2, '0')}</span>
              <span className="flex-1">{c.q}</span>
              <span className="text-ink-400 transition-transform group-open:rotate-45">+</span>
            </summary>
            <p className="mt-2 pl-10 text-[15px] leading-relaxed text-ink-600">{c.a}</p>
          </details>
        ))}
      </div>

      <div className="mt-16 flex flex-col items-start gap-5 bg-ink-900 p-8 text-white md:flex-row md:items-center md:justify-between">
        <div>
          <p className="text-[20px] font-bold">직접 재현해보세요</p>
          <p className="mt-1 text-[14px] text-ink-300">결제 화면에서 장애 시나리오를 고르고, 운영 콘솔에서 대사를 돌려보세요.</p>
        </div>
        <div className="flex gap-2">
          <Link to="/" className="btn bg-white text-ink-900 hover:bg-ink-100">상품 고르기</Link>
          <Link to="/admin" className="btn border border-ink-600 text-white hover:border-white">운영 콘솔</Link>
        </div>
      </div>
    </Page>
  )
}
