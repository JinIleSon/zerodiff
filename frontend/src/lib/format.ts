export const won = (n: number) => `${n.toLocaleString('ko-KR')}원`

// 서버는 UTC로 내려준다. 보는 사람 위치와 상관없이 한국 시간으로 보여준다.
export const dateTime = (iso?: string | null) =>
  iso ? new Date(iso).toLocaleString('ko-KR', { timeZone: 'Asia/Seoul', month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit', second: '2-digit', hourCycle: 'h23' }) : '-'

export const shortId = (s?: string | null) => (s ? (s.length > 14 ? `${s.slice(0, 6)}…${s.slice(-6)}` : s) : '-')

/** 상품 번호를 매장 품번처럼 보여준다. 예: ZD-002 */
export const sku = (id: number) => `ZD-${String(id).padStart(3, '0')}`
