import { expectAccessible } from "../support/accessibility.ts"
import { ADMIN, GENERIC_GAME } from "../support/cast.ts"
import { expect, test } from "../support/fixtures.ts"
import { addPlayers, playerRow, startRecording } from "../support/playForm.ts"

// Journey 18. The test starts as the Admin, whose Player is Dora.

test("an Admin merges a duplicate Player, whose Play moves along", async ({ page }) => {
  await test.step("Bence has played, and is really Anna", async () => {
    await startRecording(page, GENERIC_GAME)
    await addPlayers(page, ["Bence"])
    await playerRow(page, ADMIN.player).getByTestId("score").fill("25")
    await playerRow(page, "Bence").getByTestId("score").fill("30")
    await page.getByTestId("save-play").click()
    await expect(page).toHaveURL(/\/plays\/[\w-]+$/)
  })

  const play = page.url()

  await page.goto("/players")
  const bence = page.getByTestId("player-row").filter({ hasText: "Bence" })

  await test.step("Dora took part in the same Play, so she can't be the one who stays", async () => {
    await bence.getByTestId("player-actions").click()
    await page.getByTestId("merge-player").click()
    await page.getByTestId("merge-into").selectOption({ label: ADMIN.player })
    await expect(page.getByTestId("played-together").getByTestId("play-link")).toHaveCount(1)
    await expect(page.getByTestId("confirm-merge")).toBeDisabled()
    await expectAccessible(page)
  })

  await test.step("Anna can", async () => {
    await page.getByTestId("merge-into").selectOption({ label: "Anna" })
    await expect(page.getByTestId("merge-summary")).toContainText("1 play moves from Bence to Anna")
    await expectAccessible(page)
    await page.getByTestId("confirm-merge").click()
    await expect(bence).toHaveCount(0)
  })

  await test.step("the Play is Anna's now, with its Result", async () => {
    await page.goto(play)
    const first = page.getByTestId("result-row").first()
    await expect(first).toContainText("Anna")
    await expect(first.getByTestId("total")).toHaveText("30")
  })
})
