import { Link, useSearchParams } from 'react-router'
import { Page, Title } from '../components/Section'

export default function PaymentFail() {
  const [params] = useSearchParams()
  const orderId = params.get('orderId')
  return (
    <Page narrow>
      <Title eyebrow="결제 실패">결제를 완료하지 못했어요</Title>
      <p className="text-[15px] text-ink-700">{params.get('message') ?? '결제창에서 결제가 취소됐어요.'}</p>
      {params.get('code') && <p className="mono mt-1 text-ink-400">{params.get('code')}</p>}
      <div className="mt-8 flex gap-2">
        <Link to="/" className="btn-ghost">상점으로</Link>
        {orderId && <Link to={`/checkout/${orderId}`} className="btn-primary">다시 결제하기</Link>}
      </div>
    </Page>
  )
}
