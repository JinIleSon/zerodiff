import { sku } from '../lib/format'

/** 상품 사진 대신 상품 색을 그대로 깐 견본 타일. 품번과 분류만 작게 얹는다. */
export default function ProductArt({ id, color, category, className = '', small = false }: { id: number; color: string; category: string; className?: string; small?: boolean }) {
  const ink = isLight(color) ? 'text-black/55' : 'text-white/70'
  return (
    <div className={`relative overflow-hidden ${className}`} style={{ backgroundColor: color }}>
      {!small && (
        <>
          <span className={`mono absolute left-3 top-3 text-[11px] ${ink}`}>{category}</span>
          <span className={`mono absolute bottom-3 right-3 text-[11px] ${ink}`}>{sku(id)}</span>
        </>
      )}
    </div>
  )
}

function isLight(hex: string) {
  const n = parseInt(hex.slice(1), 16)
  return (0.299 * (n >> 16) + 0.587 * ((n >> 8) & 255) + 0.114 * (n & 255)) > 160
}
