import { useTranslation } from "react-i18next"
import { Link } from "react-router"
import { api, type Game, type Play } from "@/api/client"
import { GameIcon } from "@/features/games/GameIcon"
import { useGameName } from "@/features/games/useGameModules"
import { useCurrentAccount } from "@/features/session/useSession"
import { formatRecentDay } from "@/lib/dates"

/** How many recent Plays are offered to play again. */
const OFFERED = 3

/**
 * How many of the signed-in Player's recent Plays are looked through for them: enough that a
 * Game played many times in a row still leaves room for others. A page of the play history is
 * as long.
 */
const LOOKED_THROUGH = 50

/**
 * The quickest way to record a Play: the last few Plays the signed-in Player took part in, each
 * a link to the form with the same Game, Players and choices already filled in. Each Game is
 * offered once, with its most recent Play.
 *
 * @param games the Games in the catalogue; a Play of a Game that is no longer there is left out
 */
export function PlayAgain({ games }: { games: Game[] }) {
  const { t } = useTranslation()
  const gameName = useGameName()
  const account = useCurrentAccount()
  const recent = api.useQuery("get", "/api/plays", {
    params: { query: { playerId: [account.playerId], limit: LOOKED_THROUGH } },
  })

  // The Plays come newest first, so the first Play of a Game is its most recent.
  const offered = new Set<string>()
  const offers = (recent.data?.plays ?? [])
    .filter((play) => {
      if (!games.some((game) => game.id === play.game.id) || offered.has(play.game.id)) {
        return false
      }
      offered.add(play.game.id)
      return true
    })
    .slice(0, OFFERED)

  // Nothing to offer, or not loaded yet: the Games below are the way to start.
  if (offers.length === 0) {
    return null
  }
  return (
    <section className="space-y-2" data-testid="play-again">
      <h2 className="text-sm font-medium">{t("games.playAgain")}</h2>
      <ul className="divide-y rounded-lg border">
        {offers.map((play) => {
          const names = playersOf(play)
            .map((player) => player.name)
            .join(", ")
          const game = games.find((candidate) => candidate.id === play.game.id)
          return (
            <li key={play.id}>
              {/* The link is named by its text, so what is read out starts with what is seen
                  (WCAG 2.5.3, "Label in Name"): someone using voice control says what they see.
                  The spaces keep the Game, the Players and the day apart as words, and the
                  hidden words at the end say what the link does. */}
              <Link
                to={`/plays/new?game=${play.game.id}&again=${play.id}`}
                className="flex items-center gap-3 px-3 py-2.5 hover:bg-muted/50"
                data-testid="play-again-offer"
              >
                {game && <GameIcon game={game} />}
                <span className="min-w-0 flex-1">
                  <span className="block font-medium">{gameName(play.game)}</span>{" "}
                  <span className="block truncate text-sm text-muted-foreground">{names}</span>
                </span>{" "}
                <span className="shrink-0 text-sm text-muted-foreground">
                  {formatRecentDay(play.playedOn)}
                </span>
                <span className="sr-only">{t("games.playAgainOffer")}</span>
              </Link>
            </li>
          )
        })}
      </ul>
    </section>
  )
}

/** A Play's Players, in the order they were entered. */
function playersOf(play: Play) {
  return play.results.map((result) => result.player)
}
