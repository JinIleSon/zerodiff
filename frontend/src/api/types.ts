export type Product = {
  id: number
  name: string
  description: string
  category: string
  price: number
  colorHex: string
}

export type OrderStatus = 'CREATED' | 'PAID' | 'PAYMENT_FAILED' | 'PARTIALLY_REFUNDED' | 'REFUNDED'

export type Order = {
  orderNumber: string
  orderName: string
  totalAmount: number
  status: OrderStatus
  createdAt: string
  items: { productId: number; productName: string; unitPrice: number; quantity: number }[]
}

export type PaymentStatus = 'READY' | 'IN_PROGRESS' | 'DONE' | 'UNKNOWN' | 'ABORTED' | 'PARTIAL_CANCELED' | 'CANCELED'

export type Payment = {
  orderNumber: string
  paymentKey: string | null
  status: PaymentStatus
  amount: number
  balanceAmount: number
  method: string | null
  approvedAt: string | null
  failureCode: string | null
  failureMessage: string | null
  manualReview: boolean
  checkCount: number
  nextCheckAt: string | null
  updatedAt: string
}

export type PaymentEvent = { type: string; source: string; detail: string | null; createdAt: string }

export type PaymentCancel = { amount: number; reason: string; status: string; failureMessage: string | null; createdAt: string }

export type PaymentDetail = { payment: Payment; events: PaymentEvent[]; cancels: PaymentCancel[] }

export type DemoScenario = 'NONE' | 'TIMEOUT_AFTER_APPROVAL' | 'TIMEOUT_BEFORE_PG'

export type ClientConfig = { pgMode: 'toss' | 'fake'; tossClientKey: string; simulatorAvailable?: boolean }

export type AdminSummary = { byStatus: Record<PaymentStatus, number>; manualReview: number; unresolvedMismatches: number }

export type ReconciliationRun = {
  id: number
  targetDate: string
  trigger: string
  status: string
  pgCount: number
  internalCount: number
  matchedCount: number
  mismatchCount: number
  skippedCount: number
  error: string | null
  startedAt: string
  finishedAt: string | null
}

export type ReconciliationItem = {
  id: number
  runId: number
  orderNumber: string | null
  paymentKey: string
  mismatchType: string
  internalStatus: string | null
  pgStatus: string | null
  internalAmount: number | null
  pgAmount: number | null
  internalBalance: number | null
  pgBalance: number | null
  resolved: boolean
  resolution: string | null
  resolvedAt: string | null
}

export type WebhookEvent = {
  id: number
  eventType: string | null
  orderId: string | null
  status: string
  attempts: number
  lastError: string | null
  receivedAt: string
}
