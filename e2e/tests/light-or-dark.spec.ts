import { expectAccessible } from "../support/accessibility.ts"
import { ADMIN, GENERIC_GAME } from "../support/cast.ts"
import { expect, test } from "../support/fixtures.ts"
import { playerRow, startRecording } from "../support/playForm.ts"

// Journey 16. The test starts as the Admin, on a device that is set to light.
test("switching to dark lasts after a reload, and the main pages are easy to read in dark", async ({
  page,
  api,
}) => {
  // The page is dark while its <html> element has the class "dark".
  const html = page.locator("html")

  await test.step("choosing dark in Settings", async () => {
    await page.goto("/")
    await expect(html).not.toContainClass("dark")
    await page.getByTestId("account-menu").click()
    await page.getByTestId("settings").click()
    await page.getByTestId("light-or-dark-dark").click()
    await expect(html).toContainClass("dark")
    await expectAccessible(page)
  })

  await test.step("after a reload", async () => {
    await page.reload()
    await expect(html).toContainClass("dark")
    await expect(page.getByTestId("light-or-dark-dark")).toBeChecked()
  })

  await test.step("the main pages, with a Play on them, in dark", async () => {
    // The start page before there is a Play to play again: axe finds a problem of its own in
    // the offers to play again, in light as much as in dark.
    await page.goto("/")
    await expect(page.getByTestId("record-play").first()).toBeVisible()
    await expectAccessible(page)

    // A Play for the pages to show, recorded through the API: what matters here is how it looks.
    const games = await api.get("/api/games")
    const players = await api.get("/api/players")
    const idOf = (name: string) => players.find((player) => player.name === name)?.id ?? ""
    await api.post("/api/plays", {
      gameId: games.find((game) => game.name === GENERIC_GAME)?.id ?? "",
      playedOn: new Date().toISOString().slice(0, 10),
      recordingMode: "POINTS",
      setup: {},
      players: [
        { playerId: idOf("Anna"), scores: { total: 52 }, winner: false },
        { playerId: idOf(ADMIN.player), scores: { total: 41 }, winner: false },
      ],
    })

    await startRecording(page, GENERIC_GAME)
    await expect(playerRow(page, ADMIN.player)).toBeVisible()
    await expectAccessible(page)

    await page.getByTestId("nav-plays").click()
    await page.getByTestId("play-summary").click()
    await expect(page.getByTestId("result-row")).toHaveCount(2)
    await expectAccessible(page)

    // The red of a button for something that can't be undone.
    await page.getByTestId("play-actions").click()
    await page.getByTestId("delete-play").click()
    await expect(page.getByTestId("confirm")).toBeVisible()
    await expectAccessible(page)
    await page.keyboard.press("Escape")

    await page.getByTestId("nav-games").click()
    const game = page.getByTestId("game-row").filter({ hasText: GENERIC_GAME })
    await game.getByTestId("game-actions").click()
    await page.getByTestId("game-statistics").click()
    await expect(page.getByTestId("stats-row")).toHaveCount(2)
    await expectAccessible(page)
  })

  await test.step("Same as this device follows the device as it switches", async () => {
    await page.getByTestId("account-menu").click()
    await page.getByTestId("settings").click()
    await page.getByTestId("light-or-dark-device").click()
    await expect(html).not.toContainClass("dark")

    // As a phone does at sunset, while Board Keeper is open.
    await page.emulateMedia({ colorScheme: "dark" })
    await expect(html).toContainClass("dark")
    await page.emulateMedia({ colorScheme: "light" })
    await expect(html).not.toContainClass("dark")
  })
})
