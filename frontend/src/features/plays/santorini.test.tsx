import { waitFor } from "@testing-library/react"
import userEvent from "@testing-library/user-event"
import { http, HttpResponse } from "msw"
import { expect, test } from "vitest"
import type { NewPlay, Play } from "@/api/client"
import {
  bence,
  bencePlayer,
  doraPlayer,
  gamesAre,
  playCanBeEntered,
  playIs,
  santorini,
  signedInAs,
} from "@/test/api"
import { santoriniModule } from "@/test/gameModules"
import { optionOf, playerRow } from "@/test/playForm"
import { page } from "@/test/queries"
import { renderApp } from "@/test/renderApp"
import { server } from "@/test/server"

// A Game without points: Santorini is won by a move, so only its winner is recorded, and the
// recorder can't switch to points. Nobody can tie, so it has one winner. Each Player can have a God
// Power, offered by name.

/** A Play of Santorini as the server would answer it. */
const santoriniPlay: Play = {
  id: "0193a000-0000-7000-8000-0000000000fc",
  game: { id: santorini.id, name: santorini.name, moduleKey: "santorini" },
  gameModuleId: santoriniModule.id,
  playedOn: "2026-03-14",
  recordingMode: "WINNER_ONLY",
  setup: { goldenFleece: "false" },
  cooperative: false,
  results: [
    {
      player: bencePlayer,
      scores: {},
      setup: { godPower: "apollo" },
      markedWinner: false,
      won: false,
    },
    { player: doraPlayer, scores: {}, setup: { godPower: "pan" }, markedWinner: true, won: true },
  ],
  recordedBy: bencePlayer,
  recordedAt: "2026-03-14T12:00:00Z",
  canChange: true,
}

function playsCanBeRecorded() {
  const sent: NewPlay[] = []
  server.use(
    http.post("*/api/plays", async ({ request }) => {
      sent.push((await request.json()) as NewPlay)
      return HttpResponse.json(santoriniPlay)
    }),
  )
  playIs(santoriniPlay)
  return sent
}

async function startRecording() {
  signedInAs(bence)
  gamesAre([santorini])
  playCanBeEntered()
  renderApp(`/plays/new?game=${santorini.id}`)
  await userEvent.selectOptions(await page.findByTestId("players-to-add"), "Dora")
}

test("only the winner is recorded, and points can't be chosen", async () => {
  const sent = playsCanBeRecorded()
  await startRecording()

  expect(page.getByTestId("recorded-as")).toHaveTextContent("Winner only")
  expect(page.queryByTestId("change-recording")).not.toBeInTheDocument()
  expect(page.queryByTestId("score-pad")).not.toBeInTheDocument()
  expect(playerRow("Bence").queryByTestId("score")).not.toBeInTheDocument()

  await userEvent.selectOptions(playerRow("Bence").getByTestId("player-setup-godPower"), "Apollo")
  await userEvent.selectOptions(playerRow("Dora").getByTestId("player-setup-godPower"), "Pan")
  await userEvent.click(playerRow("Dora").getByTestId("won"))
  await userEvent.click(page.getByTestId("save-play"))

  await waitFor(() => expect(sent).toHaveLength(1))
  expect(sent[0]).toMatchObject({
    recordingMode: "WINNER_ONLY",
    players: [
      { playerId: bencePlayer.id, winner: false, setup: { godPower: "apollo" } },
      { playerId: doraPlayer.id, winner: true, setup: { godPower: "pan" } },
    ],
  })
  expect(sent[0].players.every((player) => player.scores === undefined)).toBe(true)
})

test("the gods and heroes of Golden Fleece are offered once it is ticked", async () => {
  playsCanBeRecorded()
  await startRecording()
  const godPower = () => playerRow("Bence").getByTestId("player-setup-godPower")

  expect(optionOf(godPower(), "aeolus")).toBeUndefined()
  expect(optionOf(godPower(), "achilles")).toBeUndefined()
  await userEvent.click(page.getByTestId("expansion-goldenFleece"))
  expect(optionOf(godPower(), "aeolus")).toHaveTextContent("Aeolus")
  expect(optionOf(godPower(), "achilles")).toHaveTextContent("Achilles (Hero)")
})

test("a play has one winner: ticking another unticks the one before", async () => {
  playsCanBeRecorded()
  await startRecording()
  const won = (name: string) => playerRow(name).getByTestId("won")

  await userEvent.click(won("Bence"))
  await userEvent.click(won("Dora"))

  expect(won("Dora")).toBeChecked()
  expect(won("Bence")).not.toBeChecked()
})

test("the God Powers are offered by name", async () => {
  playsCanBeRecorded()
  await startRecording()
  await userEvent.click(page.getByTestId("expansion-goldenFleece"))
  const godPower = playerRow("Bence").getByTestId("player-setup-godPower") as HTMLSelectElement

  // The module lists them by the numbers on the cards: Apollo, Athena, Pan, Aeolus, Achilles.
  expect(Array.from(godPower.options).map((option) => option.textContent)).toEqual([
    "God Power",
    "Achilles (Hero)",
    "Aeolus",
    "Apollo",
    "Athena",
    "Pan",
  ])
})
