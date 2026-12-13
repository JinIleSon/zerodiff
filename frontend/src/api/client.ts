import type {
  AdminSummary, ClientConfig, DemoScenario, Order, Payment, PaymentDetail, Product,
  ReconciliationItem, ReconciliationRun, WebhookEvent,
} from './types'

// 환경변수가 비어 있으면 개발 중엔 로컬 서버, 배포 빌드에선 Render 서버를 쓴다.
const DEFAULT_API_BASE = import.meta.env.PROD ? 'https://zerodiff-api.onrender.com' : 'http://localhost:8080'
const ENV_API_BASE = (import.meta.env.VITE_API_BASE_URL as string | undefined)?.trim().replace(/\/$/, '')
export const API_BASE = ENV_API_BASE || DEFAULT_API_BASE

export class ApiError extends Error {
  constructor(public status: number, public code: string, message: string) {
    super(message)
  }
}

export type ApiResult<T> = { status: number; data: T; replayed: boolean }

async function request<T>(path: string, init: RequestInit & { idempotencyKey?: string } = {}): Promise<ApiResult<T>> {
  const headers: Record<string, string> = { 'Content-Type': 'application/json' }
  if (init.idempotencyKey) headers['Idempotency-Key'] = init.idempotencyKey
  const res = await fetch(`${API_BASE}${path}`, { ...init, headers: { ...headers, ...(init.headers as object) } })
  const text = await res.text()
  const body = text ? JSON.parse(text) : null
  if (!res.ok) {
    throw new ApiError(res.status, body?.code ?? 'ERROR', body?.message ?? `요청이 실패했어요 (${res.status})`)
  }
  return { status: res.status, data: body as T, replayed: res.headers.get('Idempotent-Replayed') === 'true' }
}

const get = <T>(path: string) => request<T>(path).then((r) => r.data)
const post = <T>(path: string, body?: unknown, idempotencyKey?: string) =>
  request<T>(path, { method: 'POST', body: body === undefined ? undefined : JSON.stringify(body), idempotencyKey })

export const api = {
  config: () => get<ClientConfig>('/api/config'),
  products: () => get<Product[]>('/api/products'),
  product: (id: number) => get<Product>(`/api/products/${id}`),

  createOrder: (customerKey: string, items: { productId: number; quantity: number }[]) =>
    post<Order>('/api/orders', { customerKey, items }).then((r) => r.data),
  order: (orderNumber: string) => get<Order>(`/api/orders/${orderNumber}`),
  orders: (customerKey: string) => get<Order[]>(`/api/orders?customerKey=${encodeURIComponent(customerKey)}`),

  setScenario: (orderNumber: string, scenario: DemoScenario) =>
    request(`/api/demo/orders/${orderNumber}/scenario`, { method: 'PUT', body: JSON.stringify({ scenario }) }),
  simAuthenticate: (orderId: string, amount: number) =>
    post<{ paymentKey: string }>('/api/demo/sim-pg/authenticate', { orderId, amount }).then((r) => r.data),
  fakeAuthenticate: (orderId: string, amount: number) =>
    post<{ paymentKey: string }>('/api/dev/fake-pg/authenticate', { orderId, amount }).then((r) => r.data),
  pgSideCancel: (orderNumber: string, amount?: number) =>
    post<{ pgStatus: string; pgBalance: number }>(`/api/demo/orders/${orderNumber}/pg-side-cancel${amount ? `?amount=${amount}` : ''}`).then((r) => r.data),

  confirm: (idempotencyKey: string, body: { paymentKey: string; orderId: string; amount: number }) =>
    post<Payment>('/api/payments/confirm', body, idempotencyKey),
  cancel: (idempotencyKey: string, orderNumber: string, body: { amount?: number; reason: string }) =>
    post<Payment>(`/api/payments/${orderNumber}/cancel`, body, idempotencyKey),
  paymentDetail: (orderNumber: string) => get<PaymentDetail>(`/api/payments/${orderNumber}`),

  admin: {
    summary: () => get<AdminSummary>('/api/admin/summary'),
    payments: (filter: string) =>
      get<Payment[]>(`/api/admin/payments${filter === 'REVIEW' ? '?manualReview=true' : filter ? `?status=${filter}` : ''}`),
    runRecovery: () => post<{ processed: number }>('/api/admin/recovery/run').then((r) => r.data),
    webhooks: () => get<WebhookEvent[]>('/api/admin/webhooks'),
    runReconciliation: () => post<ReconciliationRun>('/api/admin/reconciliations').then((r) => r.data),
    runs: () => get<ReconciliationRun[]>('/api/admin/reconciliations'),
    items: (runId: number) => get<ReconciliationItem[]>(`/api/admin/reconciliations/${runId}/items`),
    resolve: (itemId: number) => post<ReconciliationItem>(`/api/admin/reconciliations/items/${itemId}/resolve`).then((r) => r.data),
  },
}
