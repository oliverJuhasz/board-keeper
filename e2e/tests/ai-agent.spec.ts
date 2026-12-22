import type { APIRequestContext } from "@playwright/test"
import { expectAccessible } from "../support/accessibility.ts"
import { ADMIN, GENERIC_GAME, PASSWORD } from "../support/cast.ts"
import { expect, test } from "../support/fixtures.ts"

// Journey 15. The test starts as the Admin, whose Player is Dora: only an Admin may use API Keys
// to begin with.
test("an AI agent looks a rule up and records a Play through the MCP server, with an API Key from Settings", async ({
  page,
  playwright,
}) => {
  const { apiKey, address } =
    await test.step("an API Key, and the MCP server's address", async () => {
      await page.goto("/settings")
      await page.getByTestId("create-api-key").click()
      await page.getByTestId("api-key-name").fill("Claude")
      await page.getByTestId("api-key-password").fill(PASSWORD)
      await page.getByTestId("save-api-key").click()
      const apiKey = await page.getByTestId("api-key-secret").inputValue()
      await page.getByTestId("api-key-done").click()

      // The address people reach Board Keeper at, with /mcp after it.
      const address = new URL("/mcp", page.url()).toString()
      await expect(page.getByTestId("mcp-address")).toHaveValue(address)
      await expectAccessible(page)
      return { apiKey, address }
    })

  // An agent's app: no cookies, only the API Key in the Authorization header.
  const agent = await playwright.request.newContext({
    extraHTTPHeaders: { Authorization: `Bearer ${apiKey}` },
  })
  const tool = toolsAt(agent, address)

  await test.step("the agent looks a rule up in a Rulebook from the installation's folder", async () => {
    const { games } = await tool("list_games")
    const calico = games.find((game: { name: string }) => game.name === "Calico").id
    const found = await tool("search_rulebooks", { gameId: calico, words: "resigning" })
    expect(found.rulebooks[0]).toMatchObject({
      title: "Complete rules",
      passages: [{ heading: "Leaving the table", page: "2" }],
    })
  })

  const playId = await test.step("the agent records a Play", async () => {
    const me = await tool("who_am_i")
    expect(me.playerName).toBe(ADMIN.player)
    const games = await tool("list_games")
    const azul = games.games.find((game: { name: string }) => game.name === GENERIC_GAME).id
    const players = await tool("list_players")
    const anna = players.players.find((player: { name: string }) => player.name === "Anna").id

    const recorded = await tool("record_play", {
      play: {
        gameId: azul,
        playedOn: new Date().toISOString().slice(0, 10),
        recordingMode: "POINTS",
        players: [
          { playerId: me.playerId, scores: { total: 48 } },
          { playerId: anna, scores: { total: 61 } },
        ],
      },
    })
    return recorded.play.id as string
  })

  await agent.dispose()

  await test.step("the Play is in the play history, with its Results", async () => {
    await page.goto("/plays")
    const newest = page.getByTestId("play-summary").first()
    await expect(newest).toHaveAttribute("href", `/plays/${playId}`)
    await expect(newest).toContainText(GENERIC_GAME)

    await newest.click()
    const results = page.getByTestId("result-row")
    await expect(results.nth(0)).toContainText("Anna")
    await expect(results.nth(0).getByTestId("placing")).toHaveText("1")
    await expect(results.nth(1)).toContainText(ADMIN.player)
  })
})

/**
 * Calls the MCP server's tools as an agent's app does: one JSON-RPC request in a POST for each
 * call. Every answer comes as JSON in the text of its result; a refused call fails the test.
 */
function toolsAt(agent: APIRequestContext, address: string) {
  let id = 0
  return async (name: string, args: Record<string, unknown> = {}) => {
    const response = await agent.post(address, {
      headers: { Accept: "application/json, text/event-stream" },
      data: { jsonrpc: "2.0", id: ++id, method: "tools/call", params: { name, arguments: args } },
    })
    await expect(response, await response.text()).toBeOK()
    const { result } = await response.json()
    expect(result.isError, result.content[0].text).toBeFalsy()
    return JSON.parse(result.content[0].text)
  }
}
