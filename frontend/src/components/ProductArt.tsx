import { sku } from '../lib/format'

// 카탈로그 도식처럼 단색 실루엣만 그린다. 그라데이션·아이콘 없이.
const shapes: Record<string, { fill?: string; stroke?: string }> = {
  OUTER: { fill: 'M33 15 44 11 50 24 56 11 67 15 83 31 79 79 73 79 71 47 71 89 29 89 29 47 27 79 21 79 17 31Z', stroke: 'M50 24 50 89' },
  TOP: { fill: 'M31 21 42 17Q50 25 58 17L69 21 85 37 77 45 70 40 70 83 30 83 30 40 23 45 15 37Z' },
  BOTTOM: { fill: 'M31 13 69 13 73 87 56 87 50 39 44 87 27 87Z' },
  ACC: { fill: 'M28 18 72 18 72 32 62 32 62 86 50 86 50 32 46 32 46 74 34 74 34 32 28 32Z', stroke: 'M50 80 62 80M34 68 46 68' },
  BAG: { fill: 'M27 41 73 41 77 83 23 83Z', stroke: 'M37 41Q50 12 63 41' },
  SHOES: { fill: 'M13 67 13 54Q30 52 40 43L52 45Q60 58 80 60Q88 62 88 70L88 74 13 74Z', stroke: 'M13 69 88 69' },
}

/** 상품 사진 대신 상품 색 바탕에 같은 계열 실루엣을 얹은 견본 타일 */
export default function ProductArt({ id, color, category, className = '', small = false }: { id: number; color: string; category: string; className?: string; small?: boolean }) {
  const light = isLight(color)
  const ink = light ? 'text-black/55' : 'text-white/70'
  const tone = shade(color, light ? -0.12 : 0.12)
  const s = shapes[category] ?? shapes.TOP
  return (
    <div className={`relative overflow-hidden ${className}`} style={{ backgroundColor: color }}>
      <svg viewBox="0 0 100 100" className="absolute inset-[16%] size-[68%]" aria-hidden>
        {s.fill && <path d={s.fill} fill={tone} />}
        {s.stroke && <path d={s.stroke} fill="none" stroke={shade(color, light ? -0.22 : 0.22)} strokeWidth="1.2" />}
      </svg>
      {!small && (
        <>
          <span className={`mono absolute bottom-3 left-3 text-[11px] ${ink}`}>{category}</span>
          <span className={`mono absolute bottom-3 right-3 text-[11px] ${ink}`}>{sku(id)}</span>
        </>
      )}
    </div>
  )
}

function shade(hex: string, amount: number) {
  const n = parseInt(hex.slice(1), 16)
  const f = (c: number) => Math.round(amount < 0 ? c * (1 + amount) : c + (255 - c) * amount)
  return `rgb(${f(n >> 16)}, ${f((n >> 8) & 255)}, ${f(n & 255)})`
}

function isLight(hex: string) {
  const n = parseInt(hex.slice(1), 16)
  return (0.299 * (n >> 16) + 0.587 * ((n >> 8) & 255) + 0.114 * (n & 255)) > 160
}
