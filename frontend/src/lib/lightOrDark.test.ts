import { afterEach, expect, test, vi } from "vitest"
import { deviceIs } from "@/test/device"
// "?raw" imports a file's text as it is, here the page the browser loads first.
import indexHtml from "../../index.html?raw"
import { chooseLightOrDark, chosenLightOrDark, followLightOrDark } from "./lightOrDark"

afterEach(() => vi.unstubAllGlobals())

const page = document.documentElement

test("starts the same as the device, and follows it when it switches", () => {
  const switchDevice = deviceIs("dark")
  followLightOrDark()

  expect(chosenLightOrDark()).toBe("device")
  expect(page).toHaveClass("dark")

  switchDevice("light")
  expect(page).not.toHaveClass("dark")

  switchDevice("dark")
  expect(page).toHaveClass("dark")
})

test("a choice of light or dark goes before the device's", () => {
  const switchDevice = deviceIs("dark")
  followLightOrDark()

  chooseLightOrDark("light")
  expect(page).not.toHaveClass("dark")
  switchDevice("dark")
  expect(page).not.toHaveClass("dark")

  chooseLightOrDark("dark")
  switchDevice("light")
  expect(page).toHaveClass("dark")
  expect(chosenLightOrDark()).toBe("dark")
  expect(localStorage.getItem("boardkeeper.lightOrDark")).toBe("dark")

  chooseLightOrDark("device")
  expect(page).not.toHaveClass("dark")
})

test.each([
  { chosen: null, device: "dark", dark: true },
  { chosen: null, device: "light", dark: false },
  { chosen: "device", device: "dark", dark: true },
  { chosen: "light", device: "dark", dark: false },
  { chosen: "dark", device: "light", dark: true },
] as const)(
  "index.html shows the page as the app does, before the app runs: chosen $chosen, device $device",
  ({ chosen, device, dark }) => {
    if (chosen) {
      localStorage.setItem("boardkeeper.lightOrDark", chosen)
    }
    deviceIs(device)

    // The script without a type, which the browser runs at once; the app is a module.
    const script = /<script>([\s\S]*?)<\/script>/.exec(indexHtml)?.[1]
    expect(script).toBeDefined()
    new Function(script!)()
    expect(page.classList.contains("dark")).toBe(dark)

    // The app, once it runs, agrees.
    page.classList.remove("dark")
    followLightOrDark()
    expect(page.classList.contains("dark")).toBe(dark)
  },
)
