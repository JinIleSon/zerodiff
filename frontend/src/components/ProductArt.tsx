import { Footprints, Gem, Shirt, ShoppingBag, Wind } from 'lucide-react'

const icons: Record<string, typeof Shirt> = { OUTER: Wind, TOP: Shirt, BOTTOM: Shirt, ACC: Gem, BAG: ShoppingBag, SHOES: Footprints }

/** 상품 사진 대신 상품 색으로 만든 그라데이션 타일 */
export default function ProductArt({ color, category, className = '' }: { color: string; category: string; className?: string }) {
  const Icon = icons[category] ?? ShoppingBag
  const light = isLight(color)
  return (
    <div className={`relative overflow-hidden ${className}`}
      style={{ background: `radial-gradient(120% 90% at 20% 10%, ${shade(color, 28)} 0%, ${color} 45%, ${shade(color, -30)} 100%)` }}>
      <div className="absolute -right-10 -bottom-10 size-48 rounded-full opacity-20 blur-2xl" style={{ background: shade(color, 60) }} />
      <Icon className={`absolute left-1/2 top-1/2 size-1/3 -translate-x-1/2 -translate-y-1/2 ${light ? 'text-black/25' : 'text-white/35'}`} strokeWidth={1.2} />
    </div>
  )
}

function shade(hex: string, percent: number) {
  const n = parseInt(hex.slice(1), 16)
  const f = (c: number) => Math.max(0, Math.min(255, Math.round(c + (percent / 100) * (percent > 0 ? 255 - c : c))))
  const r = f(n >> 16), g = f((n >> 8) & 255), b = f(n & 255)
  return `rgb(${r}, ${g}, ${b})`
}

function isLight(hex: string) {
  const n = parseInt(hex.slice(1), 16)
  return (0.299 * (n >> 16) + 0.587 * ((n >> 8) & 255) + 0.114 * (n & 255)) > 180
}
