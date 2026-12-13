import type { PaymentEvent } from '../api/types'
import { dateTime } from '../lib/format'

const meta: Record<string, { label: string; tone: string }> = {
  CONFIRM_REQUESTED: { label: '승인 요청', tone: 'bg-ink-400' },
  CONFIRM_SUCCEEDED: { label: '승인 완료', tone: 'bg-emerald-500' },
  CONFIRM_REJECTED: { label: 'PG 거절', tone: 'bg-rose-500' },
  CONFIRM_RESULT_UNKNOWN: { label: '결과 불명', tone: 'bg-amber-500' },
  AMOUNT_TAMPERING_BLOCKED: { label: '금액 위변조 차단', tone: 'bg-rose-500' },
  DUPLICATE_CONFIRM_BLOCKED: { label: '중복 승인 차단', tone: 'bg-brand-500' },
  RECOVERY_CHECKED: { label: '복구 확인', tone: 'bg-amber-400' },
  RECOVERY_RETRIED_CONFIRM: { label: '같은 키로 승인 재시도', tone: 'bg-amber-500' },
  RECOVERED_AS_DONE: { label: '복구: 결제 완료 확정', tone: 'bg-emerald-500' },
  RECOVERED_AS_ABORTED: { label: '복구: 실패 확정', tone: 'bg-rose-500' },
  MANUAL_REVIEW_REQUIRED: { label: '수동 확인 필요', tone: 'bg-rose-600' },
  WEBHOOK_RECEIVED: { label: '웹훅 수신', tone: 'bg-brand-500' },
  CANCEL_REQUESTED: { label: '취소 요청', tone: 'bg-ink-400' },
  CANCEL_SUCCEEDED: { label: '취소 완료', tone: 'bg-violet-500' },
  CANCEL_REJECTED: { label: '취소 거절', tone: 'bg-rose-500' },
  CANCEL_RESULT_UNKNOWN: { label: '취소 결과 불명', tone: 'bg-amber-500' },
  SYNCED_FROM_PG: { label: 'PG 기준 동기화', tone: 'bg-brand-500' },
  RECONCILIATION_MISMATCH: { label: '대사 불일치 발견', tone: 'bg-rose-500' },
}

const sourceLabel: Record<string, string> = { API: 'API', RECOVERY: '복구 스케줄러', WEBHOOK: '웹훅', RECONCILIATION: '대사', ADMIN: '운영자' }

export default function Timeline({ events }: { events: PaymentEvent[] }) {
  if (events.length === 0) return <p className="text-sm text-ink-500">아직 기록이 없어요.</p>
  return (
    <ol className="relative space-y-5 pl-6 before:absolute before:left-[7px] before:top-2 before:bottom-2 before:w-px before:bg-ink-200 dark:before:bg-ink-800">
      {events.map((e, i) => {
        const m = meta[e.type] ?? { label: e.type, tone: 'bg-ink-400' }
        return (
          <li key={i} className="relative animate-fade-up" style={{ animationDelay: `${i * 40}ms` }}>
            <span className={`absolute -left-6 top-1.5 size-3.5 rounded-full ring-4 ring-white dark:ring-ink-950 ${m.tone}`} />
            <div className="flex flex-wrap items-center gap-2">
              <span className="font-semibold">{m.label}</span>
              <span className="chip bg-ink-100 text-ink-500 dark:bg-ink-800 dark:text-ink-400">{sourceLabel[e.source] ?? e.source}</span>
              <span className="text-xs text-ink-400">{dateTime(e.createdAt)}</span>
            </div>
            {e.detail && <p className="mt-0.5 break-all text-sm text-ink-500">{e.detail}</p>}
          </li>
        )
      })}
    </ol>
  )
}
