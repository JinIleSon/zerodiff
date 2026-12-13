// 로그인 대신 브라우저마다 고유한 고객 키를 만든다. (토스 결제위젯 customerKey 규칙: 영문·숫자·-_=.@ 2~50자)
const KEY = 'zerodiff.customerKey'

export function customerKey(): string {
  let key = localStorage.getItem(KEY)
  if (!key) {
    key = `guest-${crypto.randomUUID().replaceAll('-', '').slice(0, 20)}`
    localStorage.setItem(KEY, key)
  }
  return key
}

/**
 * 주문마다 승인 요청 멱등키를 하나 만들어 세션에 둔다.
 * 새로고침하거나 뒤로 갔다 와도 같은 키로 다시 보내므로 서버는 같은 요청으로 알아본다.
 */
export function confirmIdempotencyKey(orderNumber: string): string {
  const k = `zerodiff.idem.confirm.${orderNumber}`
  let key = sessionStorage.getItem(k)
  if (!key) {
    key = crypto.randomUUID()
    sessionStorage.setItem(k, key)
  }
  return key
}
