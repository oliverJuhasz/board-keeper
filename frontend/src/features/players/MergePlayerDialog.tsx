import { useQueryClient } from "@tanstack/react-query"
import { useState } from "react"
import { useTranslation } from "react-i18next"
import { api, type Player } from "@/api/client"
import { FormProblem } from "@/components/FormProblem"
import { QuietLink } from "@/components/QuietLink"
import { SelectField } from "@/components/SelectField"
import { Alert, AlertDescription } from "@/components/ui/alert"
import { Button } from "@/components/ui/button"
import {
  Dialog,
  DialogClose,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog"
import { useGameName } from "@/features/games/useGameModules"
import { formatDay } from "@/lib/dates"

/**
 * Merges a duplicate Player into the one who stays. Once that one is chosen, the server says how
 * many Plays would move, or which Plays stand in the way because both took part in them.
 */
export function MergePlayerDialog({
  player,
  players,
  onClose,
}: {
  /** The duplicate, who is removed. */
  player: Player
  /** Every Player, to choose the one who stays from. */
  players: Player[]
  onClose: () => void
}) {
  const { t } = useTranslation()
  const queryClient = useQueryClient()
  const gameName = useGameName()
  const [intoId, setIntoId] = useState("")
  const into = players.find((other) => other.id === intoId)

  const review = api.useQuery(
    "get",
    "/api/players/{id}/merge",
    { params: { path: { id: player.id }, query: { into: intoId } } },
    // Always asked afresh: a Play may have been recorded or corrected since the last time.
    { enabled: intoId !== "", gcTime: 0, staleTime: 0 },
  )
  const merge = api.useMutation("post", "/api/players/{id}/merge", {
    onSuccess: () => {
      // The duplicate's name can be in anything loaded so far: Plays, statistics, Invites.
      void queryClient.invalidateQueries()
      onClose()
    },
  })

  const names = { name: player.name, into: into?.name }
  const inTheWay = review.data?.playedTogether ?? []
  const ready = review.isSuccess && !review.isFetching && inTheWay.length === 0

  return (
    <Dialog open onOpenChange={(open) => !open && onClose()}>
      <DialogContent data-testid="merge-player-dialog">
        <DialogHeader>
          <DialogTitle>{t("players.mergeDialog.title", names)}</DialogTitle>
          <DialogDescription>{t("players.mergeDialog.description", names)}</DialogDescription>
        </DialogHeader>
        <FormProblem error={merge.error ?? review.error} />
        <SelectField
          label={t("players.mergeDialog.into")}
          value={intoId}
          onChange={(id) => {
            merge.reset()
            setIntoId(id)
          }}
          options={[
            { value: "", label: t("players.mergeDialog.choose") },
            ...players
              .filter((other) => other.id !== player.id)
              .map((other) => ({ value: other.id, label: other.name })),
          ]}
          testId="merge-into"
        />
        {/* A screen reader reads this out when it changes. */}
        <div aria-live="polite">
          {into && review.isFetching ? (
            <p className="text-muted-foreground">{t("players.mergeDialog.checking")}</p>
          ) : inTheWay.length > 0 ? (
            <Alert variant="destructive" data-testid="played-together">
              <AlertDescription>
                <p>{t("players.mergeDialog.playedTogether", names)}</p>
                <ul className="max-h-40 list-disc overflow-y-auto pl-5">
                  {inTheWay.map((play) => (
                    <li key={play.playId}>
                      <QuietLink to={`/plays/${play.playId}`} data-testid="play-link">
                        {`${formatDay(play.playedOn)}, ${gameName(play.game)}`}
                      </QuietLink>
                    </li>
                  ))}
                </ul>
              </AlertDescription>
            </Alert>
          ) : review.data ? (
            <p data-testid="merge-summary">
              {review.data.plays === 0
                ? t("players.mergeDialog.noPlays", names)
                : t("players.mergeDialog.plays", { ...names, count: review.data.plays })}
            </p>
          ) : null}
        </div>
        <DialogFooter>
          <DialogClose render={<Button type="button" variant="outline" />}>
            {t("common.cancel")}
          </DialogClose>
          <Button
            variant="destructive"
            disabled={!ready || merge.isPending}
            onClick={() =>
              merge.mutate({
                params: { path: { id: player.id } },
                body: { intoPlayerId: intoId },
              })
            }
            data-testid="confirm-merge"
          >
            {t("players.mergeDialog.confirm")}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  )
}
