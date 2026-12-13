import { useQuery } from '@tanstack/react-query'
import { Link } from 'react-router'
import { api } from '../api/client'
import { ErrorBox, Page, Spinner, Title } from '../components/Section'
import StatusBadge from '../components/StatusBadge'
import { customerKey } from '../lib/customer'
import { dateTime, won } from '../lib/format'

export default function Orders() {
  const { data, isLoading, error } = useQuery({ queryKey: ['orders'], queryFn: () => api.orders(customerKey()) })
  return (
    <Page>
      <Title sub="이 브라우저에서 주문한 내역이에요." aside={data && <span className="text-[13px] text-ink-500">총 <b className="text-ink-900">{data.length}</b>건</span>}>주문 내역</Title>
      {isLoading && <Spinner />}
      {error && <ErrorBox error={error} />}
      {data?.length === 0 && <p className="py-16 text-center text-[15px] text-ink-500">아직 주문이 없어요.</p>}
      {data && data.length > 0 && (
        <div>
          <div className="hidden grid-cols-[140px_200px_1fr_120px_100px] gap-4 border-b border-ink-200 pb-2.5 text-[12px] text-ink-500 md:grid">
            <span>주문일시</span><span>주문번호</span><span>상품</span><span className="text-right">결제 금액</span><span className="text-right">상태</span>
          </div>
          <ul className="divide-y divide-ink-200 border-b border-ink-200">
            {data.map((o) => (
              <li key={o.orderNumber}>
                <Link to={o.status === 'CREATED' ? `/checkout/${o.orderNumber}` : `/orders/${o.orderNumber}`}
                  className="grid grid-cols-[1fr_auto] gap-x-4 gap-y-1 py-4 transition-colors hover:bg-ink-50 md:grid-cols-[140px_200px_1fr_120px_100px] md:items-center">
                  <span className="mono text-ink-500">{dateTime(o.createdAt)}</span>
                  <span className="mono hidden md:block">{o.orderNumber}</span>
                  <span className="col-span-2 truncate text-[15px] font-semibold md:col-span-1">{o.orderName}</span>
                  <span className="text-[15px] font-bold md:text-right">{won(o.totalAmount)}</span>
                  <span className="row-start-1 col-start-2 text-right md:row-auto md:col-auto"><StatusBadge status={o.status} /></span>
                </Link>
              </li>
            ))}
          </ul>
        </div>
      )}
    </Page>
  )
}
