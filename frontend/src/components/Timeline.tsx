import type { PaymentEvent } from '../api/types'
import { dateTime } from '../lib/format'

type Tone = 'ok' | 'warn' | 'bad' | 'info' | 'muted'
const meta: Record<string, { label: string; tone: Tone }> = {
  CONFIRM_REQUESTED: { label: '승인 요청', tone: 'muted' },
  CONFIRM_SUCCEEDED: { label: '승인 완료', tone: 'ok' },
  CONFIRM_REJECTED: { label: 'PG 거절', tone: 'bad' },
  CONFIRM_RESULT_UNKNOWN: { label: '결과 불명', tone: 'warn' },
  AMOUNT_TAMPERING_BLOCKED: { label: '금액 위변조 차단', tone: 'bad' },
  DUPLICATE_CONFIRM_BLOCKED: { label: '중복 승인 차단', tone: 'info' },
  RECOVERY_CHECKED: { label: '복구 확인', tone: 'warn' },
  RECOVERY_RETRIED_CONFIRM: { label: '같은 키로 승인 재시도', tone: 'warn' },
  RECOVERED_AS_DONE: { label: '복구: 결제 완료 확정', tone: 'ok' },
  RECOVERED_AS_ABORTED: { label: '복구: 실패 확정', tone: 'bad' },
  MANUAL_REVIEW_REQUIRED: { label: '수동 확인 필요', tone: 'bad' },
  WEBHOOK_RECEIVED: { label: '웹훅 수신', tone: 'info' },
  CANCEL_REQUESTED: { label: '취소 요청', tone: 'muted' },
  CANCEL_SUCCEEDED: { label: '취소 완료', tone: 'info' },
  CANCEL_REJECTED: { label: '취소 거절', tone: 'bad' },
  CANCEL_RESULT_UNKNOWN: { label: '취소 결과 불명', tone: 'warn' },
  SYNCED_FROM_PG: { label: 'PG 기준 동기화', tone: 'info' },
  RECONCILIATION_MISMATCH: { label: '대사 불일치 발견', tone: 'bad' },
}
const dot: Record<Tone, string> = { ok: 'bg-emerald-600', warn: 'bg-amber-500', bad: 'bg-accent', info: 'bg-ink-900', muted: 'bg-ink-300' }
const sourceLabel: Record<string, string> = { API: 'API', RECOVERY: '복구 스케줄러', WEBHOOK: '웹훅', RECONCILIATION: '대사', ADMIN: '운영자' }

/** 결제 이벤트 로그. 시간순으로 한 줄씩 쌓인다. */
export default function Timeline({ events }: { events: PaymentEvent[] }) {
  if (events.length === 0) return <p className="py-3 text-[14px] text-ink-500">아직 기록이 없어요.</p>
  return (
    <ol className="divide-y divide-ink-200 border-b border-ink-200">
      {events.map((e, i) => {
        const m = meta[e.type] ?? { label: e.type, tone: 'muted' as Tone }
        return (
          <li key={i} className="grid grid-cols-[112px_1fr] gap-x-4 py-3 md:grid-cols-[120px_1fr_auto]">
            <span className="mono pt-px text-ink-500">{dateTime(e.createdAt)}</span>
            <div className="min-w-0">
              <p className="flex items-center gap-2 text-[14px] font-semibold"><span className={`size-1.5 shrink-0 ${dot[m.tone]}`} />{m.label}</p>
              {e.detail && <p className="mt-0.5 break-all text-[13px] text-ink-500">{e.detail}</p>}
            </div>
            <span className="col-start-2 mt-1 text-[12px] text-ink-400 md:col-start-3 md:mt-0">{sourceLabel[e.source] ?? e.source}</span>
          </li>
        )
      })}
    </ol>
  )
}
