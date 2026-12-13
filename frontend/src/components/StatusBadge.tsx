const styles: Record<string, string> = {
  DONE: 'bg-emerald-50 text-emerald-700 dark:bg-emerald-950 dark:text-emerald-300',
  PAID: 'bg-emerald-50 text-emerald-700 dark:bg-emerald-950 dark:text-emerald-300',
  PROCESSED: 'bg-emerald-50 text-emerald-700 dark:bg-emerald-950 dark:text-emerald-300',
  COMPLETED: 'bg-emerald-50 text-emerald-700 dark:bg-emerald-950 dark:text-emerald-300',
  UNKNOWN: 'bg-amber-50 text-amber-700 dark:bg-amber-950 dark:text-amber-300',
  IN_PROGRESS: 'bg-brand-50 text-brand-600 dark:bg-brand-500/15 dark:text-brand-400',
  READY: 'bg-ink-100 text-ink-600 dark:bg-ink-800 dark:text-ink-300',
  CREATED: 'bg-ink-100 text-ink-600 dark:bg-ink-800 dark:text-ink-300',
  RUNNING: 'bg-brand-50 text-brand-600 dark:bg-brand-500/15 dark:text-brand-400',
  ABORTED: 'bg-rose-50 text-rose-700 dark:bg-rose-950 dark:text-rose-300',
  PAYMENT_FAILED: 'bg-rose-50 text-rose-700 dark:bg-rose-950 dark:text-rose-300',
  FAILED: 'bg-rose-50 text-rose-700 dark:bg-rose-950 dark:text-rose-300',
  PARTIAL_CANCELED: 'bg-violet-50 text-violet-700 dark:bg-violet-950 dark:text-violet-300',
  PARTIALLY_REFUNDED: 'bg-violet-50 text-violet-700 dark:bg-violet-950 dark:text-violet-300',
  CANCELED: 'bg-ink-100 text-ink-700 dark:bg-ink-800 dark:text-ink-300',
  REFUNDED: 'bg-ink-100 text-ink-700 dark:bg-ink-800 dark:text-ink-300',
  IGNORED: 'bg-ink-100 text-ink-500 dark:bg-ink-800 dark:text-ink-400',
}

const labels: Record<string, string> = {
  DONE: '결제 완료', PAID: '결제 완료', UNKNOWN: '확인 중', IN_PROGRESS: '승인 중', READY: '대기',
  CREATED: '결제 전', ABORTED: '실패', PAYMENT_FAILED: '결제 실패', PARTIAL_CANCELED: '부분 취소',
  PARTIALLY_REFUNDED: '부분 환불', CANCELED: '취소됨', REFUNDED: '환불 완료',
}

export default function StatusBadge({ status, raw = false }: { status: string; raw?: boolean }) {
  return <span className={`chip ${styles[status] ?? 'bg-ink-100 text-ink-600 dark:bg-ink-800'}`}>{raw ? status : labels[status] ?? status}</span>
}
