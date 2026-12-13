import { useMutation, useQuery } from '@tanstack/react-query'
import { Link, useNavigate } from 'react-router'
import { Minus, Plus } from 'lucide-react'
import { api } from '../api/client'
import ProductArt from '../components/ProductArt'
import { Page, Row, Spinner, Steps, Title } from '../components/Section'
import { useCart } from '../lib/cart'
import { customerKey } from '../lib/customer'
import { sku, won } from '../lib/format'

export default function Cart() {
  const cart = useCart()
  const navigate = useNavigate()
  const { data: products } = useQuery({ queryKey: ['products'], queryFn: api.products })
  const lines = cart.lines
    .map((l) => ({ ...l, product: products?.find((p) => p.id === l.productId) }))
    .filter((l) => l.product)
  const total = lines.reduce((s, l) => s + l.product!.price * l.quantity, 0)

  const order = useMutation({
    mutationFn: () => api.createOrder(customerKey(), cart.lines),
    onSuccess: (o) => { cart.clear(); navigate(`/checkout/${o.orderNumber}`) },
  })

  return (
    <Page>
      <Steps current={0} />
      <Title>장바구니</Title>
      {cart.lines.length === 0 ? (
        <div className="py-16 text-center">
          <p className="text-[15px] text-ink-500">장바구니가 비어 있어요.</p>
          <Link to="/" className="btn-primary mt-6">상품 보러 가기</Link>
        </div>
      ) : (
        <div className="grid gap-10 md:grid-cols-[1fr_340px]">
          <ul className="divide-y divide-ink-200 border-b border-ink-200">
            {lines.map(({ product: p, quantity }) => (
              <li key={p!.id} className="flex gap-4 py-5 first:pt-0">
                <Link to={`/products/${p!.id}`}><ProductArt id={p!.id} color={p!.colorHex} category={p!.category} small className="size-24 shrink-0" /></Link>
                <div className="min-w-0 flex-1">
                  <p className="text-[13px] font-semibold">ZERODIFF <span className="mono ml-1 font-normal text-ink-400">{sku(p!.id)}</span></p>
                  <p className="mt-0.5 truncate text-[15px]">{p!.name}</p>
                  <div className="mt-3 flex items-center justify-between">
                    <div className="flex h-8 items-center border border-ink-300">
                      <button className="grid size-8 place-items-center hover:bg-ink-50" onClick={() => cart.setQuantity(p!.id, quantity - 1)} aria-label="빼기"><Minus size={12} /></button>
                      <span className="mono w-8 text-center">{quantity}</span>
                      <button className="grid size-8 place-items-center hover:bg-ink-50" onClick={() => cart.setQuantity(p!.id, quantity + 1)} aria-label="더하기"><Plus size={12} /></button>
                    </div>
                    <span className="text-[15px] font-bold">{won(p!.price * quantity)}</span>
                  </div>
                </div>
                <button className="self-start text-[13px] text-ink-400 underline underline-offset-2 hover:text-ink-900" onClick={() => cart.remove(p!.id)}>삭제</button>
              </li>
            ))}
          </ul>
          <aside className="h-fit border border-ink-900 p-5 md:sticky md:top-24">
            <p className="mb-2 text-[15px] font-bold">주문 금액</p>
            <Row label="상품 금액">{won(total)}</Row>
            <Row label="배송비">0원</Row>
            <div className="mt-2 border-t border-ink-200 pt-2"><Row label="결제 예정 금액" strong>{won(total)}</Row></div>
            <button className="btn-primary mt-4 h-14 w-full" disabled={order.isPending || !products} onClick={() => order.mutate()}>
              {order.isPending ? <Spinner /> : `${won(total)} 주문하기`}
            </button>
            {order.error && <p className="mt-3 text-[13px] text-accent">{order.error.message}</p>}
          </aside>
        </div>
      )}
    </Page>
  )
}
