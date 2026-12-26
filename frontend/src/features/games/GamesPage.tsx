import { useQueryClient } from "@tanstack/react-query"
import { ChevronRightIcon, PlusIcon } from "lucide-react"
import { useRef, useState } from "react"
import { useTranslation } from "react-i18next"
import { Link } from "react-router"
import { api, type Game } from "@/api/client"
import { ActionsMenu } from "@/components/ActionsMenu"
import { ConfirmDialog } from "@/components/ConfirmDialog"
import { PageHeader } from "@/components/PageHeader"
import { QueryState } from "@/components/QueryState"
import { Button } from "@/components/ui/button"
import { DropdownMenuItem } from "@/components/ui/dropdown-menu"
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from "@/components/ui/table"
import { PlayAgain } from "@/features/plays/PlayAgain"
import { WaitingPlays } from "@/features/plays/WaitingPlays"
import { rulebooksPath, useHasRulebooks } from "@/features/rulebooks/useRulebooks"
import { useCan } from "@/features/session/useSession"
import { formatRecentDay } from "@/lib/dates"
import { GameDialog } from "./GameDialog"
import { GameIcon } from "./GameIcon"
import { useRecordedAs } from "./recordedAs"
import { useGameModules, useGameName } from "./useGameModules"

type OpenDialog = { kind: "add" } | { kind: "edit" | "remove"; game: Game } | undefined

/**
 * The start page: where a Play is recorded from, in as few taps as possible. Recent Plays are
 * offered to play again with the same Players. Below them come the Games, the most recently
 * played first, and a tap on a Game opens the form for a Play of it.
 *
 * It is also the catalogue of Games, where they are added, edited and removed.
 */
export function GamesPage() {
  const { t } = useTranslation()
  const queryClient = useQueryClient()
  const can = useCan()
  const recordedAs = useRecordedAs()
  const gameName = useGameName()
  const hasRulebooks = useHasRulebooks()
  const [dialog, setDialog] = useState<OpenDialog>()
  // The button that opens the dialog for a new Game, to give focus back to once it closes.
  const addButton = useRef<HTMLButtonElement>(null)
  const games = api.useQuery("get", "/api/games")
  const lastPlayed = api.useQuery("get", "/api/plays/last-played")
  // Not drawn here, but loaded, so the device keeps them (persistence.ts): the form for a Play is
  // drawn from them, also when it is opened without a connection.
  useGameModules()
  const close = () => setDialog(undefined)
  const records = can("CREATE_PLAYS")

  /** The day a Game was last played, or undefined if it never was. */
  const lastPlayedOn = (game: Game) =>
    lastPlayed.data?.find((entry) => entry.gameId === game.id)?.playedOn
  // The most recently played first. Games never played follow, in the catalogue's order, by
  // name. toSorted() keeps the order of Games it calls equal.
  const recentFirst = (games.data ?? []).toSorted((a, b) =>
    (lastPlayedOn(b) ?? "").localeCompare(lastPlayedOn(a) ?? ""),
  )

  const remove = api.useMutation("delete", "/api/games/{id}", {
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["get", "/api/games"] })
      close()
    },
  })

  return (
    <div className="space-y-6">
      <PageHeader
        title={records ? t("games.startTitle") : t("games.title")}
        description={records ? t("games.startDescription") : t("games.description")}
        action={
          can("CREATE_GAMES") && (
            <Button
              ref={addButton}
              onClick={() => setDialog({ kind: "add" })}
              data-testid="add-game"
            >
              <PlusIcon />
              {t("games.add")}
            </Button>
          )
        }
      />

      {/* Plays recorded on this device without a connection, not sent yet. They show whatever
          else could be loaded. */}
      {records && <WaitingPlays />}

      <QueryState
        // Without a connection, when the device hasn't kept when each Game was last played, the
        // Games are shown in the catalogue's order rather than not at all.
        queries={lastPlayed.fetchStatus === "paused" ? [games] : [games, lastPlayed]}
        loading={t("games.loading")}
        failed={t("games.loadFailed")}
      >
        {() =>
          games.data?.length === 0 ? (
            <p className="text-muted-foreground" data-testid="no-games">
              {t("games.empty")}
            </p>
          ) : (
            <div className="space-y-6">
              {records && <PlayAgain games={games.data ?? []} />}
              <Table>
                <TableHeader>
                  <TableRow>
                    <TableHead>{t("games.name")}</TableHead>
                    {/* Left out on a phone, where the row needs its width for the buttons. */}
                    <TableHead className="hidden sm:table-cell">{t("games.recorded")}</TableHead>
                    <TableHead />
                  </TableRow>
                </TableHeader>
                <TableBody>
                  {recentFirst.map((game) => (
                    // "relative" lets the Game's link stretch over the whole row, so a tap
                    // anywhere on it opens the form. The menu is lifted above the link.
                    <TableRow key={game.id} className="relative" data-testid="game-row">
                      <TableCell>
                        <div className="flex items-center gap-3">
                          <GameIcon game={game} />
                          <div className="min-w-0 whitespace-normal">
                            {records ? (
                              <Link
                                to={`/plays/new?game=${game.id}`}
                                aria-label={t("plays.record.actionFor", { name: gameName(game) })}
                                data-testid="record-play"
                                className="font-medium outline-none after:absolute after:inset-0 after:rounded-md focus-visible:after:ring-2 focus-visible:after:ring-ring"
                              >
                                {gameName(game)}
                              </Link>
                            ) : (
                              <span className="font-medium">{gameName(game)}</span>
                            )}
                            <span className="block text-sm text-muted-foreground">
                              {lastPlayedOn(game)
                                ? t("games.lastPlayed", {
                                    when: formatRecentDay(lastPlayedOn(game) ?? ""),
                                  })
                                : t("games.neverPlayed")}
                            </span>
                          </div>
                        </div>
                      </TableCell>
                      <TableCell
                        className="hidden text-muted-foreground sm:table-cell"
                        data-testid="recorded-as"
                      >
                        {/* A Game with a module of its own has no recording choices to show. */}
                        {game.hasOwnModule ? t("games.ownScorePad") : recordedAs(game)}
                      </TableCell>
                      <TableCell>
                        <div className="relative z-10 flex items-center justify-end gap-1">
                          <ActionsMenu
                            label={t("games.actions", { name: gameName(game) })}
                            testId="game-actions"
                          >
                            <DropdownMenuItem
                              render={<Link to={`/games/${game.id}`} />}
                              data-testid="game-statistics"
                            >
                              {t("games.statistics")}
                            </DropdownMenuItem>
                            {hasRulebooks(game.id) && (
                              <DropdownMenuItem
                                render={<Link to={rulebooksPath(game.id)} />}
                                data-testid="game-rulebooks"
                              >
                                {t("rulebooks.title")}
                              </DropdownMenuItem>
                            )}
                            {/* A Game with a module of its own is named by the module and stays
                                while the module does: there is nothing to edit or remove. */}
                            {!game.hasOwnModule && can("EDIT_GAMES") && (
                              <DropdownMenuItem
                                onClick={() => setDialog({ kind: "edit", game })}
                                data-testid="edit-game"
                              >
                                {t("games.edit")}
                              </DropdownMenuItem>
                            )}
                            {!game.hasOwnModule && can("REMOVE_GAMES") && (
                              <DropdownMenuItem
                                variant="destructive"
                                onClick={() => setDialog({ kind: "remove", game })}
                                data-testid="remove-game"
                              >
                                {t("games.remove")}
                              </DropdownMenuItem>
                            )}
                          </ActionsMenu>
                          {records && (
                            <ChevronRightIcon
                              aria-hidden
                              className="size-4 text-muted-foreground"
                            />
                          )}
                        </div>
                      </TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
            </div>
          )
        }
      </QueryState>

      {dialog?.kind === "add" && <GameDialog onClose={close} finalFocus={addButton} />}
      {dialog?.kind === "edit" && <GameDialog game={dialog.game} onClose={close} />}
      {dialog?.kind === "remove" && (
        <ConfirmDialog
          title={t("games.removeDialog.title", { name: dialog.game.name })}
          description={t("games.removeDialog.description")}
          confirm={t("games.removeDialog.confirm")}
          onConfirm={() => remove.mutate({ params: { path: { id: dialog.game.id } } })}
          pending={remove.isPending}
          error={remove.error}
          onClose={close}
        />
      )}
    </div>
  )
}
