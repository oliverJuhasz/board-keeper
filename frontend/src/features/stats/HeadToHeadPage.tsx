import { useTranslation } from "react-i18next"
import { Link, useParams } from "react-router"
import { api, type Game, type HeadToHead } from "@/api/client"
import { problemCode } from "@/api/problems"
import { PageHeader } from "@/components/PageHeader"
import { PageMessage } from "@/components/PageMessage"
import { QueryState } from "@/components/QueryState"
import { QuietLink } from "@/components/QuietLink"
import { useGameName } from "@/features/games/useGameModules"
import { useGameModuleTextsQuery } from "@/features/games/useGameModuleTexts"
import { useCurrentAccount } from "@/features/session/useSession"
import { HeadToHeadTable } from "./StatsTables"
import { usePlayedDescription } from "./usePlayedDescription"
import { useWinsOf } from "./useWinsOf"

/** The Head-to-head Record of two Players, at /players/<id>/against/<opponent's id>. */
export function HeadToHeadPage() {
  const { t } = useTranslation()
  const { id = "", opponentId = "" } = useParams()
  const record = api.useQuery("get", "/api/stats/players/{playerId}/against/{opponentId}", {
    params: { path: { playerId: id, opponentId } },
  })
  // For the names of the Games, as on a Player's page.
  const games = api.useQuery("get", "/api/games")
  const texts = useGameModuleTextsQuery()

  if (problemCode(record.error) === "players.notFound") {
    return (
      <PageMessage title={t("problems.players.notFound")}>
        <Link to="/players" className="text-foreground underline underline-offset-4">
          {t("stats.player.backToPlayers")}
        </Link>
      </PageMessage>
    )
  }
  return (
    <QueryState
      queries={[record, games, texts]}
      loading={t("stats.player.loading")}
      failed={t("stats.player.loadFailed")}
    >
      {() => record.data && <HeadToHeadDetails record={record.data} games={games.data ?? []} />}
    </QueryState>
  )
}

function HeadToHeadDetails({ record, games }: { record: HeadToHead; games: Game[] }) {
  const { t } = useTranslation()
  const account = useCurrentAccount()
  const gameName = useGameName()
  const outOf = useWinsOf()
  const playedDescription = usePlayedDescription("headToHead")
  const { name, opponentName, plays } = record
  // Plays recorded with only the winner, when that was someone else.
  const unknown = plays - record.ahead - record.behind - record.tied
  const players = [
    { id: record.playerId, name },
    { id: record.opponentId, name: opponentName },
  ]
  // The play history can show the Plays of one's own Player with another, but not those of any two.
  const companion = players.some((player) => player.id === account.playerId)
    ? players.find((player) => player.id !== account.playerId)
    : undefined

  return (
    <div className="space-y-8">
      <PageHeader
        title={t("stats.headToHead.pageTitle", { name, opponent: opponentName })}
        description={playedDescription(record, t("stats.headToHead.neverPlayed"))}
      />

      {plays === 0 ? (
        <p className="text-muted-foreground" data-testid="no-stats">
          {t("stats.headToHead.empty")}
        </p>
      ) : (
        <>
          <div className="space-y-2">
            <dl
              className="grid grid-cols-[auto_1fr] gap-x-6 gap-y-1 text-muted-foreground"
              data-testid="head-to-head-summary"
            >
              <dt>{t("stats.headToHead.finishedAhead", { name })}</dt>
              <dd className="tabular-nums">{outOf(record.ahead, plays)}</dd>
              <dt>{t("stats.headToHead.finishedAhead", { name: opponentName })}</dt>
              <dd className="tabular-nums">{outOf(record.behind, plays)}</dd>
              {record.tied > 0 && (
                <>
                  <dt>{t("stats.columns.tied")}</dt>
                  <dd className="tabular-nums">{outOf(record.tied, plays)}</dd>
                </>
              )}
            </dl>
            {unknown > 0 && (
              <p className="text-sm text-muted-foreground" data-testid="order-unknown">
                {t("stats.headToHead.unknown", { count: unknown })}
              </p>
            )}
          </div>
          <HeadToHeadTable
            title={t("stats.headToHead.perGame", { name })}
            labelHeading={t("stats.columns.game")}
            // A Game removed meanwhile has no name to show: its row is left out.
            rows={record.games.flatMap((row) => {
              const game = games.find((candidate) => candidate.id === row.gameId)
              return game
                ? [
                    {
                      ...row,
                      key: game.id,
                      label: (
                        <QuietLink to={`/games/${game.id}`} data-testid="stats-link">
                          {gameName(game)}
                        </QuietLink>
                      ),
                    },
                  ]
                : []
            })}
          />
        </>
      )}
      <ul className="space-y-2 text-sm">
        {companion && plays > 0 && (
          <li>
            <QuietLink to={`/plays?mine=1&player=${companion.id}`} data-testid="plays-together">
              {t("stats.headToHead.playsWith", { name: companion.name })}
            </QuietLink>
          </li>
        )}
        {players.map((player) => (
          <li key={player.id}>
            <QuietLink to={`/players/${player.id}`} data-testid="player-stats-link">
              {t("stats.headToHead.statisticsOf", { name: player.name })}
            </QuietLink>
          </li>
        ))}
      </ul>
    </div>
  )
}
