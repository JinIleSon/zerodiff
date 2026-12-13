import { useQuery } from '@tanstack/react-query'
import { Link } from 'react-router'
import { ChevronRight } from 'lucide-react'
import { api } from '../api/client'
import { ErrorBox, Page, Spinner, Title } from '../components/Section'
import StatusBadge from '../components/StatusBadge'
import { customerKey } from '../lib/customer'
import { dateTime, won } from '../lib/format'

export default function Orders() {
  const { data, isLoading, error } = useQuery({ queryKey: ['orders'], queryFn: () => api.orders(customerKey()) })
  return (
    <Page narrow>
      <Title sub="이 브라우저에서 주문한 내역이에요.">주문 내역</Title>
      {isLoading && <Spinner />}
      {error && <ErrorBox error={error} />}
      {data?.length === 0 && <p className="text-ink-500">아직 주문이 없어요.</p>}
      <ul className="space-y-2">
        {data?.map((o) => (
          <li key={o.orderNumber}>
            <Link to={o.status === 'CREATED' ? `/checkout/${o.orderNumber}` : `/orders/${o.orderNumber}`}
              className="card flex items-center gap-4 p-5 transition hover:bg-ink-100 dark:hover:bg-ink-800">
              <div className="min-w-0 flex-1">
                <div className="flex items-center gap-2"><StatusBadge status={o.status} /><span className="text-xs text-ink-400">{dateTime(o.createdAt)}</span></div>
                <p className="mt-1.5 truncate font-semibold">{o.orderName}</p>
                <p className="text-ink-500">{won(o.totalAmount)}</p>
              </div>
              <ChevronRight className="text-ink-400" />
            </Link>
          </li>
        ))}
      </ul>
    </Page>
  )
}
