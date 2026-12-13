import { useMutation, useQuery } from '@tanstack/react-query'
import { Link, useNavigate, useParams } from 'react-router'
import { Minus, Plus } from 'lucide-react'
import { useState } from 'react'
import { api } from '../api/client'
import ProductArt from '../components/ProductArt'
import { ErrorBox, Page, Row, Spinner } from '../components/Section'
import { useCart } from '../lib/cart'
import { customerKey } from '../lib/customer'
import { sku, won } from '../lib/format'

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
      <p className="mb-5 text-[13px] text-ink-500"><Link to="/" className="hover:text-ink-900">상점</Link> <span className="mx-1.5 text-ink-300">/</span> {p.category}</p>
      <div className="grid gap-8 md:grid-cols-[1.15fr_1fr] md:gap-14">
        <ProductArt id={p.id} color={p.colorHex} category={p.category} className="aspect-square" />
        <div className="flex flex-col">
          <p className="text-[13px] font-semibold">ZERODIFF <span className="mono ml-1 font-normal text-ink-400">{sku(p.id)}</span></p>
          <h1 className="mt-2 text-[24px] font-bold leading-snug tracking-[-0.03em]">{p.name}</h1>
          <p className="mt-3 text-[26px] font-bold tracking-[-0.02em]">{won(p.price)}</p>

          <div className="mt-6 border-t border-ink-900 pt-5 text-[15px] leading-relaxed text-ink-700">{p.description}</div>

          <dl className="mt-6 divide-y divide-ink-200 border-y border-ink-200 text-[14px]">
            <div className="grid grid-cols-[88px_1fr] py-3"><dt className="text-ink-500">결제</dt><dd>토스페이먼츠 결제위젯 (테스트)</dd></div>
            <div className="grid grid-cols-[88px_1fr] py-3"><dt className="text-ink-500">배송</dt><dd>테스트 주문이라 실제로 배송되지 않아요</dd></div>
            <div className="grid grid-cols-[88px_1fr] py-3"><dt className="text-ink-500">환불</dt><dd>주문 상세에서 금액을 나눠 부분 환불할 수 있어요</dd></div>
          </dl>

          <div className="mt-6 flex items-center justify-between">
            <span className="text-[14px] text-ink-500">수량</span>
            <div className="flex h-10 items-center border border-ink-300">
              <button className="grid size-10 place-items-center hover:bg-ink-50" onClick={() => setQty((q) => Math.max(1, q - 1))} aria-label="빼기"><Minus size={14} /></button>
              <span className="mono w-10 text-center text-[14px]">{qty}</span>
              <button className="grid size-10 place-items-center hover:bg-ink-50" onClick={() => setQty((q) => Math.min(10, q + 1))} aria-label="더하기"><Plus size={14} /></button>
            </div>
          </div>
          <div className="mt-3 border-t border-ink-200 pt-2"><Row label="총 상품 금액" strong>{won(p.price * qty)}</Row></div>

          <div className="mt-6 grid grid-cols-2 gap-2 md:mt-auto">
            <button className="btn-ghost h-14" onClick={() => { cart.add(p.id, qty); setAdded(true) }}>
              {added ? '장바구니에 담았어요' : '장바구니 담기'}
            </button>
            <button className="btn-primary h-14" disabled={buyNow.isPending} onClick={() => buyNow.mutate()}>
              {buyNow.isPending ? <Spinner /> : '바로 구매'}
            </button>
          </div>
          {added && <Link to="/cart" className="mt-3 text-right text-[13px] font-semibold underline underline-offset-4">장바구니로 가기</Link>}
          {buyNow.error && <p className="mt-3 text-[13px] text-accent">{buyNow.error.message}</p>}
        </div>
      </div>
    </Page>
  )
}
