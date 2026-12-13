import { Link, useSearchParams } from 'react-router'
import { CircleAlert } from 'lucide-react'
import { Page } from '../components/Section'

export default function PaymentFail() {
  const [params] = useSearchParams()
  const orderId = params.get('orderId')
  return (
    <Page narrow>
      <div className="flex flex-col items-center text-center">
        <CircleAlert className="size-14 text-rose-500" />
        <h1 className="mt-5 text-2xl font-bold">결제를 완료하지 못했어요</h1>
        <p className="mt-2 text-ink-500">{params.get('message') ?? '결제창에서 결제가 취소됐어요.'}</p>
        {params.get('code') && <p className="mt-1 font-mono text-xs text-ink-400">{params.get('code')}</p>}
        <div className="mt-8 flex gap-3">
          <Link to="/" className="btn-ghost">홈으로</Link>
          {orderId && <Link to={`/checkout/${orderId}`} className="btn-primary">다시 결제하기</Link>}
        </div>
      </div>
    </Page>
  )
}
