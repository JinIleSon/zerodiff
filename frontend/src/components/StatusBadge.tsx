const ok = 'border-emerald-700/30 text-emerald-800'
const warn = 'border-amber-600/40 text-amber-800 bg-amber-50'
const bad = 'border-accent/40 text-accent'
const neutral = 'border-ink-300 text-ink-600'
const dark = 'border-ink-900 text-ink-900'

const styles: Record<string, string> = {
  DONE: ok, PAID: ok, PROCESSED: ok, COMPLETED: ok,
  UNKNOWN: warn, IN_PROGRESS: dark, RUNNING: dark,
  READY: neutral, CREATED: neutral, CANCELED: neutral, REFUNDED: neutral, IGNORED: neutral,
  ABORTED: bad, PAYMENT_FAILED: bad, FAILED: bad,
  PARTIAL_CANCELED: dark, PARTIALLY_REFUNDED: dark,
}

const labels: Record<string, string> = {
  DONE: '결제 완료', PAID: '결제 완료', UNKNOWN: '확인 중', IN_PROGRESS: '승인 중', READY: '대기',
  CREATED: '결제 전', ABORTED: '실패', PAYMENT_FAILED: '결제 실패', PARTIAL_CANCELED: '부분 취소',
  PARTIALLY_REFUNDED: '부분 환불', CANCELED: '취소됨', REFUNDED: '환불 완료',
}

export default function StatusBadge({ status, raw = false }: { status: string; raw?: boolean }) {
  return <span className={`chip ${styles[status] ?? neutral} ${raw ? 'font-mono font-medium' : ''}`}>{raw ? status : labels[status] ?? status}</span>
}
