import { useMutation, useQuery } from '@tanstack/react-query'
import { Link, useNavigate } from 'react-router'
import { Minus, Plus, X } from 'lucide-react'
import { api } from '../api/client'
import ProductArt from '../components/ProductArt'
import { Page, Spinner, Title } from '../components/Section'
import { useCart } from '../lib/cart'
import { customerKey } from '../lib/customer'
import { won } from '../lib/format'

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

  if (cart.lines.length === 0) {
    return (
      <Page narrow>
        <Title>장바구니가 비어 있어요</Title>
        <Link to="/" className="btn-primary">상품 보러가기</Link>
      </Page>
    )
  }

  return (
    <Page narrow>
      <Title>장바구니</Title>
      <ul className="space-y-3">
        {lines.map(({ product: p, quantity }) => (
          <li key={p!.id} className="card flex items-center gap-4 p-3">
            <ProductArt color={p!.colorHex} category={p!.category} className="size-20 shrink-0 rounded-2xl" />
            <div className="min-w-0 flex-1">
              <p className="truncate font-semibold">{p!.name}</p>
              <p className="text-ink-500">{won(p!.price * quantity)}</p>
              <div className="mt-1.5 flex items-center gap-1">
                <button className="btn-ghost btn-sm h-8 px-2.5" onClick={() => cart.setQuantity(p!.id, quantity - 1)} aria-label="빼기"><Minus size={14} /></button>
                <span className="w-8 text-center text-sm font-bold">{quantity}</span>
                <button className="btn-ghost btn-sm h-8 px-2.5" onClick={() => cart.setQuantity(p!.id, quantity + 1)} aria-label="더하기"><Plus size={14} /></button>
              </div>
            </div>
            <button className="self-start p-2 text-ink-400 hover:text-ink-700" onClick={() => cart.remove(p!.id)} aria-label="삭제"><X size={18} /></button>
          </li>
        ))}
      </ul>
      <div className="mt-6 flex items-center justify-between px-1 text-xl">
        <span className="text-ink-500">총 금액</span>
        <span className="font-bold">{won(total)}</span>
      </div>
      <button className="btn-primary mt-6 w-full" disabled={order.isPending || !products} onClick={() => order.mutate()}>
        {order.isPending ? <Spinner /> : `${won(total)} 주문하기`}
      </button>
      {order.error && <p className="mt-3 text-sm text-rose-500">{order.error.message}</p>}
    </Page>
  )
}
