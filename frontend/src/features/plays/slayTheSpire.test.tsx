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
  signedInAs,
  slayTheSpire,
} from "@/test/api"
import { slayTheSpireModule } from "@/test/gameModules"
import { playerRow } from "@/test/playForm"
import { page } from "@/test/queries"
import { renderApp } from "@/test/renderApp"
import { server } from "@/test/server"

// A cooperative Game without points: only whether the group won is recorded, and the recorder
// can't switch to points. The Act a Play ended in and the Ascension level are its Variants.

/** A Play of Slay the Spire as the server would answer it. */
const spirePlay: Play = {
  id: "0193a000-0000-7000-8000-0000000000fd",
  game: { id: slayTheSpire.id, name: slayTheSpire.name, moduleKey: "slay-the-spire" },
  gameModuleId: slayTheSpireModule.id,
  playedOn: "2026-03-14",
  recordingMode: "WINNER_ONLY",
  setup: { lastAct: "actII", ascension: "3" },
  cooperative: true,
  group: { won: false, scores: {} },
  results: [
    {
      player: bencePlayer,
      scores: {},
      setup: { character: "silent" },
      markedWinner: false,
      won: false,
    },
    {
      player: doraPlayer,
      scores: {},
      setup: { character: "watcher" },
      markedWinner: false,
      won: false,
    },
  ],
  recordedBy: bencePlayer,
  recordedAt: "2026-03-14T12:00:00Z",
  canChange: true,
}

test("only whether the group won is recorded, and points can't be chosen", async () => {
  const sent: NewPlay[] = []
  server.use(
    http.post("*/api/plays", async ({ request }) => {
      sent.push((await request.json()) as NewPlay)
      return HttpResponse.json(spirePlay)
    }),
  )
  playIs(spirePlay)
  signedInAs(bence)
  gamesAre([slayTheSpire])
  playCanBeEntered()
  renderApp(`/plays/new?game=${slayTheSpire.id}`)
  await userEvent.selectOptions(await page.findByTestId("players-to-add"), "Dora")

  expect(page.queryByTestId("change-recording")).not.toBeInTheDocument()
  expect(page.queryByTestId("score-pad")).not.toBeInTheDocument()
  expect(page.getByTestId("variant-lastAct-actIII")).toBeChecked()

  await userEvent.click(page.getByTestId("variant-lastAct-actII"))
  await userEvent.selectOptions(page.getByTestId("variant-ascension"), "3")
  await userEvent.selectOptions(playerRow("Bence").getByTestId("player-setup-character"), "Silent")
  await userEvent.selectOptions(playerRow("Dora").getByTestId("player-setup-character"), "Watcher")
  await userEvent.click(page.getByTestId("group-outcome-lost"))
  // Nothing is asked for besides the outcome: no rows, and no score.
  expect(page.queryByTestId("group-score")).not.toBeInTheDocument()
  expect(page.queryByTestId("group-total")).not.toBeInTheDocument()
  await userEvent.click(page.getByTestId("save-play"))

  await waitFor(() => expect(sent).toHaveLength(1))
  expect(sent[0]).toMatchObject({
    recordingMode: "WINNER_ONLY",
    setup: { lastAct: "actII", ascension: "3" },
    players: [
      { playerId: bencePlayer.id, setup: { character: "silent" } },
      { playerId: doraPlayer.id, setup: { character: "watcher" } },
    ],
    group: { won: false },
  })
  expect(sent[0].group?.scores ?? {}).toEqual({})

  // The form has a "group-outcome" too, so wait until the page of the Play has taken its place.
  await waitFor(() => expect(page.queryByTestId("save-play")).not.toBeInTheDocument())
  expect(await page.findByTestId("group-outcome")).toBeInTheDocument()
  expect(page.queryByTestId("group-total")).not.toBeInTheDocument()
  expect(page.queryByTestId("group-rows")).not.toBeInTheDocument()
})
