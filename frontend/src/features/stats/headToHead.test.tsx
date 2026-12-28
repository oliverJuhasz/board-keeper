import { http, HttpResponse } from "msw"
import { expect, test } from "vitest"
import type { HeadToHead } from "@/api/client"
import {
  anna,
  annaPlayer,
  azul,
  bence,
  bencePlayer,
  calico,
  doraPlayer,
  gamesAre,
  problem,
  signedInAs,
} from "@/test/api"
import { inside, page } from "@/test/queries"
import { renderApp } from "@/test/renderApp"
import { server } from "@/test/server"

const annaAgainstDora: HeadToHead = {
  playerId: annaPlayer.id,
  name: "Anna",
  opponentId: doraPlayer.id,
  opponentName: "Dora",
  lastPlayedOn: "2026-03-15",
  plays: 5,
  ahead: 2,
  behind: 1,
  tied: 1,
  games: [
    { gameId: azul.id, plays: 3, ahead: 1, behind: 1, tied: 0 },
    { gameId: calico.id, plays: 2, ahead: 1, behind: 0, tied: 1 },
  ],
}

const address = `/players/${annaPlayer.id}/against/${doraPlayer.id}`

function recordIs(record: HeadToHead) {
  server.use(
    http.get(`*/api/stats/players/${record.playerId}/against/${record.opponentId}`, () =>
      HttpResponse.json(record),
    ),
  )
}

test("shows who finished ahead, in all and game by game", async () => {
  signedInAs(anna)
  gamesAre([azul, calico])
  recordIs(annaAgainstDora)

  renderApp(address)

  expect(await page.findByTestIdWith("page-title", "Anna against Dora")).toBeInTheDocument()
  expect(page.getByTestId("page-description")).toHaveTextContent(
    "Played against each other 5 times · Last played 15 March 2026",
  )
  expect(page.getByTestId("head-to-head-summary")).toHaveTextContent(
    "Anna finished ahead2 of 5 (40%)Dora finished ahead1 of 5 (20%)Tied1 of 5 (20%)",
  )
  // One Play is in neither count: only its winner was recorded, and that was someone else.
  expect(page.getByTestId("order-unknown")).toHaveTextContent("In 1 play")
  const rows = inside(page.getByTestId("head-to-head-table")).getAllByTestId("stats-row")
  expect(rows.map((row) => row.textContent)).toEqual(["Azul3110", "Calico2101"])
})

test("leads to the plays of one's own player with the other", async () => {
  signedInAs(anna)
  gamesAre([azul, calico])
  recordIs(annaAgainstDora)

  renderApp(address)

  expect(await page.findByTestId("plays-together")).toHaveAttribute(
    "href",
    `/plays?mine=1&player=${doraPlayer.id}`,
  )
})

test("two other players' record has no link to their plays", async () => {
  signedInAs(bence)
  gamesAre([azul, calico])
  recordIs({ ...annaAgainstDora, plays: 4 })

  renderApp(address)

  expect(await page.findByTestId("head-to-head-summary")).toBeInTheDocument()
  expect(page.queryByTestId("plays-together")).not.toBeInTheDocument()
  expect(page.queryByTestId("order-unknown")).not.toBeInTheDocument()
})

test("says when two players haven't played against each other", async () => {
  signedInAs(anna)
  gamesAre([])
  recordIs({
    playerId: annaPlayer.id,
    name: "Anna",
    opponentId: bencePlayer.id,
    opponentName: "Bence",
    plays: 0,
    ahead: 0,
    behind: 0,
    tied: 0,
    games: [],
  })

  renderApp(`/players/${annaPlayer.id}/against/${bencePlayer.id}`)

  expect(await page.findByTestId("no-stats")).toBeInTheDocument()
  expect(page.queryByTestId("head-to-head-table")).not.toBeInTheDocument()
})

test("says so when one of the players no longer exists", async () => {
  signedInAs(anna)
  gamesAre([])
  server.use(
    http.get("*/api/stats/players/:id/against/:opponentId", () => problem(404, "players.notFound")),
  )

  renderApp(address)

  expect(
    await page.findByTestIdWith("page-title", "This player no longer exists."),
  ).toBeInTheDocument()
})
