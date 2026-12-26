import { expectAccessible } from "../support/accessibility.ts"
import { MEMBER } from "../support/cast.ts"
import { expect, test } from "../support/fixtures.ts"

// Every Account may read the Rulebooks, whatever its Roles, so a Member does it here.
test.use({ storageState: MEMBER.state })

// Journey 17. The Rulebooks and the icon are the made-up ones of the backend's tests (support/rulebooks.yaml).
test("a rule is looked up in a Rulebook: searched for, read where it stands, and through the contents", async ({
  page,
}) => {
  // A section's heading in the text has the section's key as its id, which links lead to.
  const heading = (section: string) => page.locator(`[data-testid="rulebook-heading"]#${section}`)

  await test.step("the Game has its icon, and its menu leads to its Rulebooks", async () => {
    await page.goto("/")
    const calico = page.getByTestId("game-row").filter({ hasText: "Calico" })
    // How wide the picture itself is, which the browser knows only once it has drawn it.
    await expect(calico.getByTestId("game-icon")).toHaveJSProperty("naturalWidth", 256)
    await calico.getByTestId("game-actions").click()
    await page.getByTestId("game-rulebooks").click()
    await expect(page.getByTestId("rulebook")).toHaveText(["Complete rules", "First game"])
  })

  await test.step("a search finds the passage, also in another form of the word", async () => {
    await page.getByTestId("rulebook-words").fill("resigning")
    await page.getByTestId("search-rulebooks").click()
    const best = page.getByTestId("passage").first()
    await expect(best.getByTestId("passage-link")).toHaveText("Leaving the table")
    await expect(best.getByTestId("passage-page")).toHaveText("Page 2")
    await expectAccessible(page)
  })

  await test.step("the passage leads to where it stands in the Rulebook", async () => {
    await page.getByTestId("passage-link").first().click()
    await expect(page.getByTestId("page-title")).toHaveText("Complete rules")
    await expect(heading("leaving-the-table")).toBeFocused()
    await expect(heading("leaving-the-table")).toBeInViewport()
    await expectAccessible(page)
  })

  await test.step("the contents lead to another section, and back returns to the first", async () => {
    await page.getByTestId("show-contents").click()
    await expect(page.getByTestId("contents-link")).toHaveCount(8)
    await expectAccessible(page)
    await page.getByTestId("contents-link").filter({ hasText: "Setting up" }).click()
    await expect(page.getByTestId("contents")).toBeHidden()
    await expect(heading("setting-up")).toBeFocused()
    await expect(heading("setting-up")).toBeInViewport()

    await page.goBack()
    await expect(page).toHaveURL(/#leaving-the-table$/)
    await expect(heading("leaving-the-table")).toBeInViewport()
  })

  await test.step("back again returns to what the search found", async () => {
    await page.goBack()
    await expect(page.getByTestId("rulebook-words")).toHaveValue("resigning")
    await expect(page.getByTestId("passage").first()).toBeVisible()
  })
})
