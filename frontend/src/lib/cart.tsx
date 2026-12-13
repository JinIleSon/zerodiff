import { createContext, useContext, useEffect, useMemo, useState, type ReactNode } from 'react'

export type CartLine = { productId: number; quantity: number }

type Cart = {
  lines: CartLine[]
  count: number
  add: (productId: number, quantity?: number) => void
  setQuantity: (productId: number, quantity: number) => void
  remove: (productId: number) => void
  clear: () => void
}

const CartContext = createContext<Cart | null>(null)
const KEY = 'zerodiff.cart'

export function CartProvider({ children }: { children: ReactNode }) {
  const [lines, setLines] = useState<CartLine[]>(() => JSON.parse(localStorage.getItem(KEY) ?? '[]'))
  useEffect(() => localStorage.setItem(KEY, JSON.stringify(lines)), [lines])

  const value = useMemo<Cart>(() => ({
    lines,
    count: lines.reduce((s, l) => s + l.quantity, 0),
    add: (productId, quantity = 1) =>
      setLines((ls) => {
        const found = ls.find((l) => l.productId === productId)
        return found
          ? ls.map((l) => (l.productId === productId ? { ...l, quantity: Math.min(10, l.quantity + quantity) } : l))
          : [...ls, { productId, quantity }]
      }),
    setQuantity: (productId, quantity) =>
      setLines((ls) => ls.map((l) => (l.productId === productId ? { ...l, quantity: Math.max(1, Math.min(10, quantity)) } : l))),
    remove: (productId) => setLines((ls) => ls.filter((l) => l.productId !== productId)),
    clear: () => setLines([]),
  }), [lines])

  return <CartContext.Provider value={value}>{children}</CartContext.Provider>
}

export function useCart() {
  const ctx = useContext(CartContext)
  if (!ctx) throw new Error('CartProvider 밖에서 useCart를 썼어요')
  return ctx
}
