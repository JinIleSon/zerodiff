export const won = (n: number) => `${n.toLocaleString('ko-KR')}원`

export const dateTime = (iso?: string | null) =>
  iso ? new Date(iso).toLocaleString('ko-KR', { month: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit', second: '2-digit' }) : '-'

export const shortId = (s?: string | null) => (s ? (s.length > 14 ? `${s.slice(0, 6)}…${s.slice(-6)}` : s) : '-')
