import { vi } from "vitest"

type Look = "light" | "dark"

/**
 * Makes the device light or dark, as the browser tells it through `matchMedia`, which jsdom
 * lacks. Gives back a function that switches the device later, as a phone may at sunset.
 * A test file that uses it calls `vi.unstubAllGlobals()` after each test.
 */
export function deviceIs(look: Look) {
  let current = look
  const listeners = new Set<() => void>()
  vi.stubGlobal("matchMedia", (query: string) => ({
    get matches() {
      return query === "(prefers-color-scheme: dark)" && current === "dark"
    },
    addEventListener: (_type: string, listener: () => void) => listeners.add(listener),
    removeEventListener: (_type: string, listener: () => void) => listeners.delete(listener),
  }))

  return (now: Look) => {
    current = now
    listeners.forEach((listener) => listener())
  }
}
