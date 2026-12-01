import AxeBuilder from "@axe-core/playwright"
import { expect, type Page } from "@playwright/test"

/**
 * Checks the page as it is now with axe, which looks for what makes a page hard to use with a
 * screen reader or a keyboard, or hard to read: a button without a name, a field without a label,
 * too little contrast. A test fails on what axe calls serious or critical (ADR 0023).
 */
export async function expectAccessible(page: Page) {
  // A dialog fades in for a moment after it opens. Caught half-way, its text is still partly
  // see-through and seems to have too little contrast, so first every animation that ends has to
  // have ended. One that never ends, such as the pulse of a row that is still loading, is left.
  await page.waitForFunction(() =>
    document
      .getAnimations()
      .every(
        (animation) =>
          animation.playState !== "running" ||
          animation.effect?.getTiming().iterations === Infinity,
      ),
  )
  const { violations } = await new AxeBuilder({ page }).analyze()
  const problems = violations
    .filter((violation) => violation.impact === "serious" || violation.impact === "critical")
    .map((violation) => ({
      problem: `${violation.id}: ${violation.help}`,
      where: violation.nodes.map((node) => node.target.join(" ")),
    }))
  expect(problems, "accessibility problems").toEqual([])
}
