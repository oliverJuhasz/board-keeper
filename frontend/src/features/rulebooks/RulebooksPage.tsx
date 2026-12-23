import { BookOpenIcon, SearchIcon } from "lucide-react"
import { useState } from "react"
import { useTranslation } from "react-i18next"
import { Form, Link, useParams, useSearchParams } from "react-router"
import { api, type RulebookMatches, type RulebookPassage } from "@/api/client"
import { problemCode } from "@/api/problems"
import { PageHeader } from "@/components/PageHeader"
import { PageMessage } from "@/components/PageMessage"
import { QueryState } from "@/components/QueryState"
import { QuietLink } from "@/components/QuietLink"
import { Button } from "@/components/ui/button"
import { Input } from "@/components/ui/input"
import { useGameName } from "@/features/games/useGameModules"
import { useGameModuleTextsQuery } from "@/features/games/useGameModuleTexts"
import { RulebookText } from "./RulebookText"
import { RARELY_CHANGES, rulebookPath } from "./useRulebooks"

/** As much as the server searches for. */
const LONGEST_SEARCH = 300

/** A passage longer than this, in characters, is folded up at first, so the next ones are in sight. */
const LONG_PASSAGE = 600

/** The start of a printed page at the very end of a passage: that page belongs to the next one. */
const NEXT_PAGE = /\s*<a id="page-[^"]+"><\/a>\s*$/

/**
 * The Rulebooks of one Game, at /games/<id>/rulebooks: a search through all of them, and below it
 * the Rulebooks to read. What is searched for lives in the address (?words=…), so the browser's
 * back button returns from a Rulebook to what was found.
 */
export function RulebooksPage() {
  const { t } = useTranslation()
  const { id = "" } = useParams()
  const words = useSearchParams()[0].get("words")?.trim() ?? ""
  const gameName = useGameName()
  const games = api.useQuery("get", "/api/games")
  const texts = useGameModuleTextsQuery()
  const rulebooks = api.useQuery(
    "get",
    "/api/games/{gameId}/rulebooks",
    { params: { path: { gameId: id } } },
    RARELY_CHANGES,
  )

  if (problemCode(rulebooks.error) === "games.notFound") {
    return (
      <PageMessage title={t("problems.games.notFound")}>
        <Link to="/" className="text-foreground underline underline-offset-4">
          {t("stats.game.backToGames")}
        </Link>
      </PageMessage>
    )
  }
  return (
    <QueryState
      queries={[games, texts, rulebooks]}
      loading={t("rulebooks.loading")}
      failed={t("rulebooks.loadFailed")}
    >
      {() => {
        const game = games.data?.find((candidate) => candidate.id === id)
        return (
          <div className="space-y-6">
            <PageHeader title={t("rulebooks.title")} description={game ? gameName(game) : ""} />
            {rulebooks.data?.length === 0 ? (
              <p className="text-muted-foreground" data-testid="no-rulebooks">
                {t("rulebooks.none")}
              </p>
            ) : (
              <>
                <SearchForm words={words} />
                {words && <Found gameId={id} words={words} />}
                <section className="space-y-2">
                  {words && <h2 className="text-sm font-medium">{t("rulebooks.all")}</h2>}
                  <ul className="divide-y rounded-lg border">
                    {rulebooks.data?.map((rulebook) => (
                      <li key={rulebook.key}>
                        <Link
                          to={rulebookPath(id, rulebook.key)}
                          className="flex items-center gap-3 px-3 py-3 font-medium outline-none hover:bg-muted/50 focus-visible:ring-2 focus-visible:ring-ring"
                          data-testid="rulebook"
                        >
                          <BookOpenIcon
                            aria-hidden
                            className="size-4 shrink-0 text-muted-foreground"
                          />
                          {rulebook.title}
                        </Link>
                      </li>
                    ))}
                  </ul>
                </section>
              </>
            )}
          </div>
        )
      }}
    </QueryState>
  )
}

/**
 * React Router's Form puts its fields into the address when it is sent, as a browser does with a
 * plain form, but without loading the app again.
 */
function SearchForm({ words }: { words: string }) {
  const { t } = useTranslation()

  return (
    <Form role="search" className="flex gap-2">
      <Input
        // Starts afresh with what is in the address. It loses the focus by that too, which puts a
        // phone's keyboard away and leaves the screen to what was found.
        key={words}
        type="search"
        name="words"
        defaultValue={words}
        maxLength={LONGEST_SEARCH}
        enterKeyHint="search"
        autoComplete="off"
        aria-label={t("rulebooks.search")}
        placeholder={t("rulebooks.searchPlaceholder")}
        data-testid="rulebook-words"
      />
      <Button type="submit" variant="outline" data-testid="search-rulebooks">
        <SearchIcon />
        {t("rulebooks.submitSearch")}
      </Button>
    </Form>
  )
}

/** What the Game's Rulebooks say about the words, for each Rulebook apart. */
function Found({ gameId, words }: { gameId: string; words: string }) {
  const { t } = useTranslation()
  const matches = api.useQuery(
    "get",
    "/api/games/{gameId}/rulebook-search",
    { params: { path: { gameId }, query: { words } } },
    RARELY_CHANGES,
  )

  return (
    <QueryState
      queries={[matches]}
      loading={t("rulebooks.searching")}
      failed={t("rulebooks.searchFailed")}
    >
      {() => {
        const count = matches.data?.reduce((sum, found) => sum + found.passages.length, 0) ?? 0
        return (
          <div className="space-y-6">
            {/* "status" has a screen reader say it once the search is done. */}
            <p role="status" className="text-sm text-muted-foreground" data-testid="passages-found">
              {count === 0
                ? t("rulebooks.nothingFound", { words })
                : t("rulebooks.found", { count })}
            </p>
            {matches.data?.map((found) => (
              <FoundInRulebook key={found.key} gameId={gameId} found={found} />
            ))}
          </div>
        )
      }}
    </QueryState>
  )
}

function FoundInRulebook({ gameId, found }: { gameId: string; found: RulebookMatches }) {
  return (
    <section className="space-y-3" data-testid="found-in-rulebook">
      <h2 className="font-heading font-semibold">{found.title}</h2>
      {found.passages.map((passage, index) => (
        // Two passages can come from one long section, so its key alone doesn't tell them apart.
        <Passage
          key={`${passage.section} ${index}`}
          path={rulebookPath(gameId, found.key)}
          passage={passage}
          address={rulebookPath(gameId, found.key, passage.section)}
        />
      ))}
    </section>
  )
}

/** @param address where the passage's section is in the Rulebook at `path` */
function Passage({
  passage,
  path,
  address,
}: {
  passage: RulebookPassage
  path: string
  address: string
}) {
  const { t } = useTranslation()
  const [unfolded, setUnfolded] = useState(passage.text.length <= LONG_PASSAGE)

  return (
    <article className="space-y-2 rounded-lg border p-3" data-testid="passage">
      <div className="flex items-baseline justify-between gap-3">
        <div>
          {passage.above.length > 0 && (
            <p className="text-xs text-muted-foreground">{passage.above.join(" › ")}</p>
          )}
          <h3 className="font-medium">
            <QuietLink to={address} data-testid="passage-link">
              {passage.heading}
            </QuietLink>
          </h3>
        </div>
        {passage.page && (
          <span className="shrink-0 text-xs text-muted-foreground" data-testid="passage-page">
            {t("rulebooks.page", { page: passage.page })}
          </span>
        )}
      </div>
      <RulebookText
        text={passage.text.replace(NEXT_PAGE, "")}
        path={path}
        // The mask fades the text out towards the cut.
        className={unfolded ? "text-sm" : "max-h-40 overflow-hidden mask-b-from-50% text-sm"}
      />
      {!unfolded && (
        <Button
          variant="ghost"
          size="sm"
          onClick={() => setUnfolded(true)}
          data-testid="show-passage"
        >
          {t("rulebooks.showAll")}
        </Button>
      )}
    </article>
  )
}
