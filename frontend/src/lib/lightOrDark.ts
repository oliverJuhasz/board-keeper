/**
 * Whether Board Keeper is shown light or dark: always light, always dark, or the same as the
 * device, which is where it starts. The choice is kept on the device only, unlike the language:
 * whether light or dark suits depends on where the device is, not on who is reading.
 *
 * The page is dark while its <html> element has the class "dark". shadcn/ui's colours in
 * index.css then switch to their dark values, and so does every Tailwind class written with the
 * `dark:` variant.
 *
 * A short script in index.html does the same as `show()` before the page is first drawn, so it
 * never flashes white on its way to dark. Keep the two in step.
 */
export type LightOrDark = "light" | "dark" | "device"

const STORAGE_KEY = "boardkeeper.lightOrDark"

/** The question that tells whether the device is set to dark, in the language of CSS. */
const DARK_DEVICE = "(prefers-color-scheme: dark)"

/** What was chosen on this device, or "device" if nothing has been. */
export function chosenLightOrDark(): LightOrDark {
  const stored = localStorage.getItem(STORAGE_KEY)
  return stored === "light" || stored === "dark" ? stored : "device"
}

/** Shows Board Keeper light or dark from now on, on this device. */
export function chooseLightOrDark(choice: LightOrDark) {
  localStorage.setItem(STORAGE_KEY, choice)
  show()
}

/**
 * Shows Board Keeper as chosen, and again whenever the device switches between light and dark,
 * as a phone may at sunset. Called once, when the app starts.
 */
export function followLightOrDark() {
  show()
  // matchMedia asks the browser a CSS media query. The answer it gives back tells, through its
  // "change" event, when the answer changes.
  window.matchMedia(DARK_DEVICE).addEventListener("change", show)
}

function show() {
  const choice = chosenLightOrDark()
  const dark = choice === "dark" || (choice === "device" && window.matchMedia(DARK_DEVICE).matches)
  document.documentElement.classList.toggle("dark", dark)
}
