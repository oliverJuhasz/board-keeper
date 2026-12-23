import { waitFor } from "@testing-library/react"
import userEvent from "@testing-library/user-event"
import { http, HttpResponse } from "msw"
import { expect, test, vi } from "vitest"
import type { Rulebook, RulebookMatches } from "@/api/client"
import { azul, bence, calico, gamesAre, problem, signedInAs } from "@/test/api"
import { inside, page } from "@/test/queries"
import { renderApp } from "@/test/renderApp"
import { server } from "@/test/server"

// Made up, like the Rulebooks of the backend's tests. Never put text of a real one here: it is
// copyrighted, and this repository is public.

const completeRules: Rulebook = {
  key: "complete-rules",
  title: "Complete rules",
  sections: [
    { key: "quilts", level: 1, heading: "Quilts" },
    { key: "setting-up", level: 2, heading: "Setting up", page: "1" },
    { key: "sewing", level: 2, heading: "Sewing", page: "2" },
    { key: "sewing-1", level: 3, heading: "Sewing", page: "2" },
  ],
  text: `# Quilts

<a id="page-1"></a>

## Setting up

Give everyone seven patches.<br>Then start [sewing](#sewing).

> # Not a section

<a id="page-2"></a>

## Sewing

| Patches | Points |
| ------: | :----- |
|       3 | five   |

### Sewing

- <a id="page-3"></a>Patches count <b onclick="alert(1)">double</b>. See [the shop](https://example.org/),
  [another file](Leaders.md) or [this](javascript:alert(1)).
- ![A cat on a quilt](cat.png)
`,
}

const firstGame = { key: "first-game", title: "First game", characters: 800 }

/** Calico has two Rulebooks, and Azul has none. */
function calicoHasRulebooks() {
  const summary = { key: completeRules.key, title: completeRules.title, characters: 4000 }
  const rulebooks = [summary, firstGame]
  signedInAs(bence)
  gamesAre([azul, calico])
  server.use(
    http.get("*/api/rulebooks", () => HttpResponse.json([{ gameId: calico.id, rulebooks }])),
    http.get(`*/api/games/${calico.id}/rulebooks`, () => HttpResponse.json(rulebooks)),
    http.get(`*/api/games/${azul.id}/rulebooks`, () => HttpResponse.json([])),
    http.get(`*/api/games/${calico.id}/rulebooks/:key`, ({ params }) =>
      params.key === completeRules.key
        ? HttpResponse.json(completeRules)
        : problem(404, "rulebooks.notFound"),
    ),
  )
}

/** Answers a search, and remembers what was searched for. */
function searchFinds(found: RulebookMatches[]) {
  const asked: (string | null)[] = []
  server.use(
    http.get(`*/api/games/${calico.id}/rulebook-search`, ({ request }) => {
      asked.push(new URL(request.url).searchParams.get("words"))
      return HttpResponse.json(found)
    }),
  )
  return asked
}

const rulebooksOfCalico = `/games/${calico.id}/rulebooks`

/** The heading of a section in the Rulebook's text. */
function headingOf(key: string) {
  return page.getAllByTestId("rulebook-heading").find((heading) => heading.id === key)
}

test("the menu of a game leads to its rulebooks, and is without them if it has none", async () => {
  calicoHasRulebooks()
  renderApp("/")

  const actionsOf = (game: string) =>
    inside(page.getByTestIdWith("game-row", game)).getByTestId("game-actions")
  await page.findByTestIdWith("game-row", "Calico")
  await userEvent.click(actionsOf("Azul"))
  expect(await page.findByTestId("game-statistics")).toBeInTheDocument()
  expect(page.queryByTestId("game-rulebooks")).not.toBeInTheDocument()
  await userEvent.keyboard("{Escape}")

  await userEvent.click(actionsOf("Calico"))
  await userEvent.click(await page.findByTestId("game-rulebooks"))

  expect(await page.findByTestIdWith("page-title", "Rulebooks")).toBeInTheDocument()
  expect(page.getByTestId("page-description")).toHaveTextContent("Calico")
  expect(page.getAllByTestId("rulebook").map((link) => link.textContent)).toEqual([
    "Complete rules",
    "First game",
  ])
})

test("the page of a game leads to its rulebooks", async () => {
  calicoHasRulebooks()
  server.use(
    http.get("*/api/stats/games/:id", ({ params }) =>
      HttpResponse.json({
        gameId: params.id,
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

  expect(await page.findByTestId("game-rulebooks")).toHaveAttribute("href", rulebooksOfCalico)
})

test("says so when a game has no rulebooks, or doesn't exist", async () => {
  calicoHasRulebooks()
  const { unmount } = renderApp(`/games/${azul.id}/rulebooks`)
  expect(await page.findByTestId("no-rulebooks")).toBeInTheDocument()
  expect(page.queryByTestId("rulebook-words")).not.toBeInTheDocument()
  unmount()

  server.use(http.get("*/api/games/:id/rulebooks", () => problem(404, "games.notFound")))
  renderApp("/games/0193a000-0000-7000-8000-0000000000ff/rulebooks")
  expect(await page.findByTestId("page-title")).toHaveTextContent("This game no longer exists.")
})

test("draws a rulebook's text", async () => {
  calicoHasRulebooks()
  renderApp(`${rulebooksOfCalico}/complete-rules`)

  const text = await page.findByTestId("rulebook-text")
  expect(page.getByTestId("page-title")).toHaveTextContent("Complete rules")
  // Each section's heading has the key that the API gives the section. A heading in a quotation
  // starts no section, so it has none.
  expect(page.getAllByTestId("rulebook-heading").map((heading) => heading.id)).toEqual([
    "quilts",
    "setting-up",
    "",
    "sewing",
    "sewing-1",
  ])
  expect(page.getAllByTestId("page-start").map((start) => [start.id, start.textContent])).toEqual([
    ["page-1", "Page 1"],
    ["page-2", "Page 2"],
    ["page-3", "Page 3"],
  ])
  expect(text.querySelectorAll("table")).toHaveLength(1)
  expect(text.querySelectorAll("p br")).toHaveLength(1)
  expect(text).toHaveTextContent("A cat on a quilt")
  expect(text.querySelector("img")).toBeNull()
})

test("a rulebook can't bring html or scripts into the page, and its links lead only to places that exist", async () => {
  calicoHasRulebooks()
  renderApp(`${rulebooksOfCalico}/complete-rules`)

  const text = await page.findByTestId("rulebook-text")
  expect(text.querySelector("b")).toBeNull()
  expect(text).toHaveTextContent('<b onclick="alert(1)">double</b>')
  expect(Array.from(text.querySelectorAll("a")).map((link) => link.getAttribute("href"))).toEqual([
    `${rulebooksOfCalico}/complete-rules#sewing`,
    "https://example.org/",
  ])
})

test("a link in the text goes to its section", async () => {
  calicoHasRulebooks()
  const scrolled = vi.spyOn(Element.prototype, "scrollIntoView")
  renderApp(`${rulebooksOfCalico}/complete-rules`)

  await userEvent.click(await page.findByTestIdWith("section-link", "sewing"))

  await waitFor(() => expect(headingOf("sewing")).toHaveFocus())
  expect(scrolled.mock.contexts).toContain(headingOf("sewing"))
  scrolled.mockRestore()
})

test("an address with a section opens the rulebook there once it has loaded", async () => {
  calicoHasRulebooks()
  const scrolled = vi.spyOn(Element.prototype, "scrollIntoView")
  renderApp(`${rulebooksOfCalico}/complete-rules#sewing-1`)

  await page.findByTestId("rulebook-text")
  await waitFor(() => expect(headingOf("sewing-1")).toHaveFocus())
  expect(scrolled.mock.contexts).toEqual([headingOf("sewing-1")])
  scrolled.mockRestore()
})

test("the contents list the sections with their pages, and go to the chosen one", async () => {
  calicoHasRulebooks()
  renderApp(`${rulebooksOfCalico}/complete-rules`)

  await userEvent.click(await page.findByTestId("show-contents"))
  const links = await page.findAllByTestId("contents-link")
  expect(links.map((link) => link.textContent)).toEqual([
    "Quilts",
    "Setting up1",
    "Sewing2",
    "Sewing2",
  ])

  await userEvent.click(links[3])
  await waitFor(() => expect(page.queryByTestId("contents")).not.toBeInTheDocument())
  await waitFor(() => expect(headingOf("sewing-1")).toHaveFocus())
})

test("a search shows the passages it finds, each leading to its section", async () => {
  calicoHasRulebooks()
  const long = "Sew. ".repeat(200)
  const asked = searchFinds([
    {
      key: "complete-rules",
      title: "Complete rules",
      passages: [
        {
          section: "sewing-1",
          heading: "Sewing",
          above: ["Quilts", "Sewing"],
          page: "2",
          text: 'Patches count **double**.\n\n<a id="page-3"></a>',
        },
        { section: "setting-up", heading: "Setting up", above: ["Quilts"], text: long },
      ],
    },
    {
      key: "first-game",
      title: "First game",
      passages: [{ section: "start", heading: "Start", above: [], text: "Just sew." }],
    },
  ])
  renderApp(rulebooksOfCalico)

  await userEvent.type(await page.findByTestId("rulebook-words"), " last patches {Enter}")

  expect(await page.findByTestId("passages-found")).toHaveTextContent("3 passages found")
  expect(asked).toEqual(["last patches"])
  expect(page.getByTestId("rulebook-words")).toHaveValue("last patches")
  const [complete, first] = page.getAllByTestId("found-in-rulebook")
  expect(first).toHaveTextContent("First game")
  const [sewing, settingUp] = inside(complete).getAllByTestId("passage")
  expect(sewing).toHaveTextContent("Quilts › Sewing")
  expect(sewing).toHaveTextContent("Patches count double.")
  expect(inside(sewing).getByTestId("passage-page")).toHaveTextContent("Page 2")
  // Page 3 starts where the passage ends, so the passage has nothing on it.
  expect(inside(sewing).queryByTestId("page-start")).not.toBeInTheDocument()
  expect(inside(sewing).getByTestId("passage-link")).toHaveAttribute(
    "href",
    `${rulebooksOfCalico}/complete-rules#sewing-1`,
  )

  // Only a long passage is folded up, with a button to show all of it.
  expect(inside(sewing).queryByTestId("show-passage")).not.toBeInTheDocument()
  await userEvent.click(inside(settingUp).getByTestId("show-passage"))
  expect(inside(settingUp).queryByTestId("show-passage")).not.toBeInTheDocument()
})

test("a search in the address is done at once, and says when it finds nothing", async () => {
  calicoHasRulebooks()
  searchFinds([])
  renderApp(`${rulebooksOfCalico}?words=dragons`)

  expect(await page.findByTestId("passages-found")).toHaveTextContent(
    "Nothing found for “dragons”.",
  )
  expect(page.getByTestId("rulebook-words")).toHaveValue("dragons")
  // The Rulebooks themselves are still there to open.
  expect(page.getAllByTestId("rulebook")).toHaveLength(2)
})

test("says so when a rulebook doesn't exist", async () => {
  calicoHasRulebooks()
  renderApp(`${rulebooksOfCalico}/leaders`)

  expect(await page.findByTestId("page-title")).toHaveTextContent("This rulebook doesn't exist.")
})
