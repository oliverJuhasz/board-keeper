import { createAsyncStoragePersister } from "@tanstack/query-async-storage-persister"
import type { Query } from "@tanstack/react-query"
import type { PersistQueryClientOptions } from "@tanstack/react-query-persist-client"

/**
 * What the app keeps on the device from the data it loads, so that the start page and the form
 * for a Play work without a connection: who is signed in, the Games, the Players, the Game
 * Modules with their texts, and the recent Plays. Everything else is loaded when it is needed.
 */
const KEPT = new Set([
  "/api/session",
  "/api/games",
  "/api/players",
  "/api/game-modules",
  "/api/game-modules/texts/{language}",
  "/api/plays/last-played",
  "/api/plays",
])

/** How long kept data is good for. Anything older is thrown away when the app starts. */
const KEPT_FOR = 30 * 24 * 60 * 60 * 1000

/**
 * TanStack Query's cache, saved in the browser's localStorage after every change (at most once
 * a second) and read back when the app starts. A query of openapi-react-query has the API's
 * address second in its key, as in ["get", "/api/games", {...}].
 */
export const persistOptions: Omit<PersistQueryClientOptions, "queryClient"> = {
  persister: createAsyncStoragePersister({
    storage: window.localStorage,
    key: "boardkeeper.cache",
  }),
  maxAge: KEPT_FOR,
  // What one version of the app kept is thrown away by any other, which loads it again: a new
  // version's answers can have another shape, and it can bring other Game Modules. Waiting Plays
  // are kept apart (waitingPlaysStore.ts) and stay.
  buster: __APP_VERSION__,
  dehydrateOptions: { shouldDehydrateQuery: shouldKeep },
}

/**
 * Whether a query's answer is kept on the device. "Signed out" never is: the cache is saved at
 * most once a second, so a page loaded right after signing in could read the "signed out" from
 * before and send the person back to sign in. Without a kept answer, the app asks the server.
 */
export function shouldKeep(query: Query) {
  const path = query.queryKey[1] as string
  if (query.state.status !== "success" || !KEPT.has(path)) {
    return false
  }
  return path !== "/api/session" || hasAccount(query.state.data)
}

function hasAccount(session: unknown) {
  return (
    typeof session === "object" && session !== null && "account" in session && !!session.account
  )
}
