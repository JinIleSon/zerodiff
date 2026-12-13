import { useQuery } from '@tanstack/react-query'
import { Link } from 'react-router'
import { ArrowRight, RefreshCcw, ShieldCheck, Scale } from 'lucide-react'
import { api } from '../api/client'
import ProductArt from '../components/ProductArt'
import { ErrorBox, Spinner } from '../components/Section'
import { won } from '../lib/format'

const pillars = [
  { icon: ShieldCheck, title: '한 번만 결제', body: '더블클릭, 새로고침, 재시도가 겹쳐도 PG 승인은 딱 한 번 호출돼요.' },
  { icon: RefreshCcw, title: '끊겨도 복구', body: '승인 응답이 끊기면 "확인 중"으로 두고, PG를 다시 조회해 결과를 확정해요.' },
  { icon: Scale, title: '매일 맞춰보기', body: 'PG 거래내역과 주문 기록을 대사해서 어긋난 결제를 찾아 고쳐요.' },
]

export default function Home() {
  const { data, isLoading, error } = useQuery({ queryKey: ['products'], queryFn: api.products })

  return (
    <>
      <section className="relative overflow-hidden">
        <div className="pointer-events-none absolute inset-0 -z-10 bg-[radial-gradient(60%_60%_at_70%_0%,rgba(49,130,246,0.14),transparent)]" />
        <div className="mx-auto max-w-6xl px-5 pb-14 pt-16 md:pb-20 md:pt-24">
          <p className="chip mb-5 bg-brand-50 text-brand-600 dark:bg-brand-500/15 dark:text-brand-400">결제 정합성 데모 커머스</p>
          <h1 className="max-w-3xl text-[40px] font-bold leading-[1.15] tracking-tight md:text-6xl">
            결제가 어긋나지 않는<br />쇼핑몰, Zerodiff
          </h1>
          <p className="mt-5 max-w-xl text-lg text-ink-500 md:text-xl">
            토스페이먼츠 테스트 결제로 직접 사보세요. 네트워크가 끊기는 상황도 버튼 하나로 재현할 수 있어요.
          </p>
          <div className="mt-8 flex flex-wrap gap-3">
            <a href="#products" className="btn-primary">상품 보러가기</a>
            <Link to="/how" className="btn-ghost">작동 원리 <ArrowRight size={18} /></Link>
          </div>
          <div className="mt-14 grid gap-3 md:grid-cols-3">
            {pillars.map(({ icon: Icon, title, body }) => (
              <div key={title} className="card p-6">
                <Icon className="mb-4 text-brand-500" size={26} />
                <p className="text-lg font-bold">{title}</p>
                <p className="mt-1.5 text-ink-500">{body}</p>
              </div>
            ))}
          </div>
        </div>
      </section>

      <section id="products" className="mx-auto max-w-6xl scroll-mt-20 px-5 pb-20">
        <h2 className="mb-6 text-2xl font-bold tracking-tight">이번 시즌 컬렉션</h2>
        {isLoading && <div className="flex items-center gap-3 text-ink-500"><Spinner /> 서버를 깨우는 중이에요. 무료 서버라 처음엔 30초쯤 걸릴 수 있어요.</div>}
        {error && <ErrorBox error={error} />}
        <div className="grid grid-cols-2 gap-x-3 gap-y-8 md:grid-cols-4 md:gap-x-5">
          {data?.map((p, i) => (
            <Link key={p.id} to={`/products/${p.id}`} className="group animate-fade-up" style={{ animationDelay: `${i * 50}ms` }}>
              <ProductArt color={p.colorHex} category={p.category} className="aspect-[4/5] rounded-3xl transition duration-500 group-hover:scale-[1.02]" />
              <p className="mt-3 text-[15px] text-ink-600 dark:text-ink-300">{p.name}</p>
              <p className="font-bold">{won(p.price)}</p>
            </Link>
          ))}
        </div>
      </section>
    </>
  )
}
