import { ListIcon, SearchIcon } from "lucide-react"
import { useEffect, useRef, useState } from "react"
import { useTranslation } from "react-i18next"
import { Link, useLocation, useNavigationType, useParams } from "react-router"
import { api, type Rulebook } from "@/api/client"
import { problemCode, problemMessage } from "@/api/problems"
import { LinkButton } from "@/components/LinkButton"
import { PageHeader } from "@/components/PageHeader"
import { PageMessage } from "@/components/PageMessage"
import { QueryState } from "@/components/QueryState"
import { Button } from "@/components/ui/button"
import { useGameName } from "@/features/games/useGameModules"
import { useGameModuleTextsQuery } from "@/features/games/useGameModuleTexts"
import { ContentsDialog } from "./ContentsDialog"
import { RulebookText } from "./RulebookText"
import { RARELY_CHANGES, rulebookPath, rulebooksPath } from "./useRulebooks"

/** One Rulebook to read, at /games/<id>/rulebooks/<key>, with "#<section>" for one of its sections. */
export function RulebookPage() {
  const { t } = useTranslation()
  const { id = "", rulebook: key = "" } = useParams()
  const gameName = useGameName()
  const games = api.useQuery("get", "/api/games")
  const texts = useGameModuleTextsQuery()
  const rulebook = api.useQuery(
    "get",
    "/api/games/{gameId}/rulebooks/{rulebook}",
    { params: { path: { gameId: id, rulebook: key } } },
    RARELY_CHANGES,
  )
  // Whether the page opened before it had the text.
  const [waited] = useState(rulebook.data === undefined)

  if (["games.notFound", "rulebooks.notFound"].includes(problemCode(rulebook.error) ?? "")) {
    return (
      <PageMessage title={problemMessage(t, rulebook.error)}>
        <Link to="/" className="text-foreground underline underline-offset-4">
          {t("stats.game.backToGames")}
        </Link>
      </PageMessage>
    )
  }
  return (
    <QueryState
      queries={[games, texts, rulebook]}
      loading={t("rulebooks.loading")}
      failed={t("rulebooks.loadFailed")}
    >
      {() => {
        const game = games.data?.find((candidate) => candidate.id === id)
        return (
          rulebook.data && (
            <RulebookToRead
              gameId={id}
              gameName={game ? gameName(game) : ""}
              rulebook={rulebook.data}
              waited={waited}
            />
          )
        )
      }}
    </QueryState>
  )
}

function RulebookToRead({
  gameId,
  gameName,
  rulebook,
  waited,
}: {
  gameId: string
  gameName: string
  rulebook: Rulebook
  waited: boolean
}) {
  const { t } = useTranslation()
  const [showsContents, setShowsContents] = useState(false)
  useSectionOfAddress(waited)

  return (
    <div className="space-y-4">
      <PageHeader title={rulebook.title} description={gameName} />
      {/* Stays at the top of the screen, because the start of a thick Rulebook is far away. */}
      <div className="sticky top-0 z-20 -mx-4 flex gap-2 border-b bg-background px-4 py-2">
        <Button
          variant="outline"
          size="sm"
          onClick={() => setShowsContents(true)}
          data-testid="show-contents"
        >
          <ListIcon />
          {t("rulebooks.contents")}
        </Button>
        <LinkButton size="sm" to={rulebooksPath(gameId)} data-testid="go-to-search">
          <SearchIcon />
          {t("rulebooks.submitSearch")}
        </LinkButton>
      </div>
      <article data-testid="rulebook-text">
        <RulebookText
          text={rulebook.text}
          path={rulebookPath(gameId, rulebook.key)}
          sections={rulebook.sections}
        />
      </article>
      {showsContents && (
        <ContentsDialog
          sections={rulebook.sections}
          path={rulebookPath(gameId, rulebook.key)}
          onClose={() => setShowsContents(false)}
        />
      )}
    </div>
  )
}

/**
 * Goes to the section named in the address. ScrollRestoration in AppLayout already scrolls to it,
 * but only if it is there when the address changes. So when the page had to wait for the text, that
 * is done here, once. The section's heading also gets the focus, except when going back or
 * forward, which returns to where the page was scrolled to and not to the heading.
 */
function useSectionOfAddress(waited: boolean) {
  const { hash, key } = useLocation()
  const wentBackOrForward = useNavigationType() === "POP"
  const late = useRef(waited)

  useEffect(() => {
    const heading = document.getElementById(sectionIn(hash))
    if (late.current) {
      heading?.scrollIntoView()
    }
    if (late.current || !wentBackOrForward) {
      heading?.focus({ preventScroll: true })
    }
    late.current = false
    // "key" is new each time a link is followed, also when it leads to the same section again.
  }, [hash, key, wentBackOrForward])
}

/** The section in an address's "#…", where letters such as "ő" are written as codes. */
function sectionIn(hash: string) {
  try {
    return decodeURIComponent(hash.slice(1))
  } catch {
    // Not a code that means anything, in an address someone typed.
    return ""
  }
}
