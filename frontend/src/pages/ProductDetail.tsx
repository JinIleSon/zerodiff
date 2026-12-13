import { useMutation, useQuery } from '@tanstack/react-query'
import { useNavigate, useParams } from 'react-router'
import { Minus, Plus } from 'lucide-react'
import { useState } from 'react'
import { api } from '../api/client'
import ProductArt from '../components/ProductArt'
import { ErrorBox, Page, Spinner } from '../components/Section'
import { useCart } from '../lib/cart'
import { customerKey } from '../lib/customer'
import { won } from '../lib/format'

export default function ProductDetail() {
  const id = Number(useParams().id)
  const navigate = useNavigate()
  const cart = useCart()
  const [qty, setQty] = useState(1)
  const [added, setAdded] = useState(false)
  const { data: p, error } = useQuery({ queryKey: ['product', id], queryFn: () => api.product(id) })

  const buyNow = useMutation({
    mutationFn: () => api.createOrder(customerKey(), [{ productId: id, quantity: qty }]),
    onSuccess: (order) => navigate(`/checkout/${order.orderNumber}`),
  })

  if (error) return <Page><ErrorBox error={error} /></Page>
  if (!p) return <Page><Spinner /></Page>

  return (
    <Page>
      <div className="grid gap-8 md:grid-cols-2 md:gap-14">
        <ProductArt color={p.colorHex} category={p.category} className="aspect-square rounded-[32px]" />
        <div className="flex flex-col">
          <p className="text-sm font-semibold text-ink-500">{p.category}</p>
          <h1 className="mt-1 text-3xl font-bold tracking-tight">{p.name}</h1>
          <p className="mt-3 text-3xl font-bold">{won(p.price)}</p>
          <p className="mt-6 leading-relaxed text-ink-600 dark:text-ink-300">{p.description}</p>

          <div className="mt-8 flex items-center justify-between rounded-2xl bg-ink-50 p-2 dark:bg-ink-900">
            <span className="pl-3 font-medium">수량</span>
            <div className="flex items-center gap-1">
              <button className="btn-ghost btn-sm" onClick={() => setQty((q) => Math.max(1, q - 1))} aria-label="빼기"><Minus size={16} /></button>
              <span className="w-10 text-center font-bold">{qty}</span>
              <button className="btn-ghost btn-sm" onClick={() => setQty((q) => Math.min(10, q + 1))} aria-label="더하기"><Plus size={16} /></button>
            </div>
          </div>
          <div className="mt-3 flex justify-between px-1 text-lg">
            <span className="text-ink-500">총 금액</span>
            <span className="font-bold">{won(p.price * qty)}</span>
          </div>

          <div className="mt-8 grid grid-cols-2 gap-3 md:mt-auto">
            <button className="btn-ghost" onClick={() => { cart.add(p.id, qty); setAdded(true) }}>
              {added ? '담았어요' : '장바구니'}
            </button>
            <button className="btn-primary" disabled={buyNow.isPending} onClick={() => buyNow.mutate()}>
              {buyNow.isPending ? <Spinner /> : '바로 구매'}
            </button>
          </div>
          {buyNow.error && <p className="mt-3 text-sm text-rose-500">{buyNow.error.message}</p>}
        </div>
      </div>
    </Page>
  )
}
