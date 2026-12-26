import { cn } from "cn"
import { useState } from "react"
import type { Game } from "@/api/client"
import { useGameName } from "./useGameModules"

/**
 * A Game's icon, or a plain tile with the first letter of its name if it has none. It only stands
 * beside the Game's name, never in place of it, so a screen reader passes over it.
 */
export function GameIcon({ game, className }: { game: Game; className?: string }) {
  const gameName = useGameName()
  // The version of the icon that couldn't be loaded, as without a connection when the browser hasn't
  // kept it. Another version is tried again.
  const [failed, setFailed] = useState<string>()
  const shape = "size-10 shrink-0 rounded-md"

  if (game.iconVersion && game.iconVersion !== failed) {
    return (
      <img
        // The version makes the address of each picture its own, so the browser may keep the
        // picture for good and still shows a new one at once.
        src={`/api/games/${game.id}/icon?version=${game.iconVersion}`}
        alt=""
        onError={() => setFailed(game.iconVersion)}
        // A picture that isn't square fills the square and loses its edges.
        className={cn(shape, "object-cover", className)}
        data-testid="game-icon"
      />
    )
  }
  return (
    <span
      aria-hidden
      className={cn(
        shape,
        "flex items-center justify-center bg-muted font-heading text-lg font-semibold text-muted-foreground select-none",
        className,
      )}
      data-testid="game-letter"
    >
      {firstLetterOf(gameName(game))}
    </span>
  )
}

/** Array.from() divides a text into whole characters, also those that take up two places in it. */
function firstLetterOf(name: string) {
  return Array.from(name)[0]?.toLocaleUpperCase()
}
