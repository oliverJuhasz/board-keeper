import { api } from "@/api/client"

/**
 * Rulebooks change only when whoever runs the Installation changes their folder and starts Board
 * Keeper again, so what was loaded is good for a while.
 */
export const RARELY_CHANGES = { staleTime: 60 * 60 * 1000 }

/**
 * Gives a function that says whether a Game has Rulebooks, so that only those Games offer them.
 * Until that is known, or without a connection, no Game does.
 */
export function useHasRulebooks() {
  const { data } = api.useQuery("get", "/api/rulebooks", {}, RARELY_CHANGES)

  return (gameId: string) => data?.some((game) => game.gameId === gameId) ?? false
}

/** The address of the page with a Game's Rulebooks. */
export function rulebooksPath(gameId: string) {
  return `/games/${gameId}/rulebooks`
}

/** The address of a Rulebook, or of one of its sections. */
export function rulebookPath(gameId: string, rulebook: string, section?: string) {
  const path = `${rulebooksPath(gameId)}/${encodeURIComponent(rulebook)}`
  return section ? `${path}#${encodeURIComponent(section)}` : path
}
