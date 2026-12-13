import { useQuery } from '@tanstack/react-query'
import { Link } from 'react-router'
import { useState } from 'react'
import { api } from '../api/client'
import ProductArt from '../components/ProductArt'
import { ErrorBox, Spinner } from '../components/Section'
import { won } from '../lib/format'

const facts = [
  { no: '01', title: '결제는 한 번만', body: '더블클릭, 새로고침, 재시도가 겹쳐도 PG 승인은 한 번만 호출돼요.' },
  { no: '02', title: '끊겨도 다시 맞춰요', body: '승인 응답이 끊기면 실패로 단정하지 않고, PG에 다시 물어 결과를 확정해요.' },
  { no: '03', title: '매일 장부를 대조해요', body: 'PG 거래내역과 우리 기록을 대사해서 어긋난 결제를 찾아내요.' },
]

const categories = [
  { value: '', label: '전체' },
  { value: 'OUTER', label: '아우터' },
  { value: 'TOP', label: '상의' },
  { value: 'BOTTOM', label: '하의' },
  { value: 'BAG', label: '가방' },
  { value: 'SHOES', label: '신발' },
  { value: 'ACC', label: '액세서리' },
]

export default function Home() {
  const { data, isLoading, error } = useQuery({ queryKey: ['products'], queryFn: api.products })
  const [category, setCategory] = useState('')
  const list = data?.filter((p) => !category || p.category === category)

  return (
    <div className="mx-auto max-w-[1200px] px-5">
      <section className="grid gap-8 border-b border-ink-200 py-12 md:grid-cols-[1.4fr_1fr] md:items-end md:py-16">
        <div>
          <p className="eyebrow mb-4">Payment-consistent commerce</p>
          <h1 className="text-[34px] font-bold leading-[1.18] tracking-[-0.04em] md:text-[52px]">
            결제가 어긋나지 않는<br />쇼핑몰
          </h1>
        </div>
        <div className="text-[15px] leading-relaxed text-ink-600">
          <p>상품을 골라 토스페이먼츠 테스트 결제로 사보세요. 결제 화면에서 네트워크 장애를 골라 재현하고, 운영 콘솔에서 복구와 대사 결과를 확인할 수 있어요.</p>
          <div className="mt-5 flex gap-5 text-[14px] font-semibold text-ink-900">
            <Link to="/how" className="underline underline-offset-4 hover:no-underline">작동 원리 보기</Link>
            <Link to="/admin" className="underline underline-offset-4 hover:no-underline">운영 콘솔 열기</Link>
          </div>
        </div>
      </section>

      <section className="grid border-b border-ink-200 md:grid-cols-3">
        {facts.map((f, i) => (
          <div key={f.no} className={`py-7 md:px-7 ${i > 0 ? 'border-t border-ink-200 md:border-l md:border-t-0' : 'md:pl-0'}`}>
            <p className="mono text-ink-400">{f.no}</p>
            <p className="mt-2 text-[17px] font-bold">{f.title}</p>
            <p className="mt-1 text-[14px] leading-relaxed text-ink-500">{f.body}</p>
          </div>
        ))}
      </section>

      <section id="products" className="scroll-mt-20 pt-12">
        <div className="mb-6 flex flex-wrap items-end justify-between gap-4 border-b-2 border-ink-900 pb-3">
          <h2 className="text-[22px] font-bold tracking-[-0.03em]">이번 시즌</h2>
          <div className="flex flex-wrap items-center text-[14px]">
            {categories.map((c, i) => (
              <span key={c.value} className="flex items-center">
                {i > 0 && <span className="mx-2.5 h-3 w-px bg-ink-300" />}
                <button onClick={() => setCategory(c.value)} className={category === c.value ? 'font-bold text-ink-900' : 'text-ink-500 hover:text-ink-900'}>{c.label}</button>
              </span>
            ))}
          </div>
        </div>
        {isLoading && <div className="flex items-center gap-3 py-8 text-[14px] text-ink-500"><Spinner /> 서버를 깨우는 중이에요. 무료 서버라 처음엔 30초쯤 걸릴 수 있어요.</div>}
        {error && <ErrorBox error={error} />}
        {list && <p className="mb-4 text-[13px] text-ink-500">상품 <span className="font-semibold text-ink-900">{list.length}</span>개</p>}
        <div className="grid grid-cols-2 gap-x-2 gap-y-10 md:grid-cols-4 md:gap-x-4">
          {list?.map((p, i) => (
            <Link key={p.id} to={`/products/${p.id}`} className="group">
              <div className="relative">
                <ProductArt id={p.id} color={p.colorHex} category={p.category} className="aspect-square" />
                <span className="mono absolute left-0 top-0 grid h-6 min-w-6 place-items-center bg-ink-900 px-1.5 text-[12px] font-semibold text-white">{i + 1}</span>
              </div>
              <p className="mt-3 text-[13px] font-semibold">ZERODIFF</p>
              <p className="mt-0.5 line-clamp-2 text-[14px] text-ink-700 group-hover:underline">{p.name}</p>
              <p className="mt-1.5 text-[15px] font-bold">{won(p.price)}</p>
            </Link>
          ))}
        </div>
      </section>
    </div>
  )
}
