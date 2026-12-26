import { fireEvent } from "@testing-library/react"
import { http, HttpResponse } from "msw"
import { expect, test } from "vitest"
import { azul, bence, calico, duel, gamesAre, signedInAs } from "@/test/api"
import { inside, page } from "@/test/queries"
import { renderApp } from "@/test/renderApp"
import { server } from "@/test/server"

const withIcon = { ...calico, iconVersion: "3f2ac1b20d9e" }
const address = `/api/games/${calico.id}/icon?version=3f2ac1b20d9e`

async function rowOf(name: string) {
  return inside(await page.findByTestIdWith("game-row", name))
}

test("each game on the start page has its icon, or the first letter of its name", async () => {
  signedInAs(bence)
  gamesAre([azul, withIcon, duel])
  renderApp("/")

  expect((await rowOf("Calico")).getByTestId("game-icon")).toHaveAttribute("src", address)
  expect((await rowOf("Calico")).queryByTestId("game-letter")).not.toBeInTheDocument()
  expect((await rowOf("Azul")).getByTestId("game-letter")).toHaveTextContent(/^A$/)
  expect((await rowOf("7 Wonders Duel")).getByTestId("game-letter")).toHaveTextContent(/^7$/)
})

test("an icon that can't be loaded gives way to the letter", async () => {
  signedInAs(bence)
  gamesAre([withIcon])
  renderApp("/")

  fireEvent.error((await rowOf("Calico")).getByTestId("game-icon"))

  expect((await rowOf("Calico")).getByTestId("game-letter")).toHaveTextContent(/^C$/)
})

test("the page of a game has its icon beside the title", async () => {
  signedInAs(bence)
  gamesAre([withIcon])
  server.use(
    http.get(`*/api/stats/games/${calico.id}`, () =>
      HttpResponse.json({
        gameId: calico.id,
        gameModuleId: calico.gameModuleId,
        plays: 0,
        players: [],
        categoryAverages: {},
        solo: [],
        victoryTypes: [],
      }),
    ),
  )
  renderApp(`/games/${calico.id}`)

  expect(await page.findByTestIdWith("page-title", "Calico")).toBeInTheDocument()
  expect(page.getByTestId("game-icon")).toHaveAttribute("src", address)
})
