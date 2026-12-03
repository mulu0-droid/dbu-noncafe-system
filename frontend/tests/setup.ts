import '@testing-library/jest-dom/vitest'
import { afterEach } from 'vitest'
import { cleanup } from '@testing-library/react'
import toast from 'react-hot-toast'

// Provide localStorage for jsdom tests when the environment does not expose it.
const createMemoryStorage = (): Storage => {
  const data = new Map<string, string>()
  return {
    get length() { return data.size },
    clear: () => data.clear(),
    getItem: (key: string) => data.get(key) ?? null,
    key: (index: number) => Array.from(data.keys())[index] ?? null,
    removeItem: (key: string) => data.delete(key),
    setItem: (key: string, value: string) => data.set(String(key), String(value)),
  } as Storage
}
Object.defineProperty(window, 'localStorage', {
  configurable: true,
  value: createMemoryStorage(),
})
afterEach(() => {
  cleanup()
  toast.remove()
  window.sessionStorage?.clear()
  window.localStorage?.clear()
  window.history.pushState({}, '', '/')
})

// jsdom lacks matchMedia (react-hot-toast reads prefers-reduced-motion).
if (!window.matchMedia) window.matchMedia = (q: string) => ({ matches: false, media: q, onchange: null, addListener() {}, removeListener() {}, addEventListener() {}, removeEventListener() {}, dispatchEvent: () => false }) as MediaQueryList
