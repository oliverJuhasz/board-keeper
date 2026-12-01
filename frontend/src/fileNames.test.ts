import { expect, test } from "vitest"

// Windows and macOS treat names that differ only in case as the same name. Imports leave out the
// extension, and Vite tries .ts before .tsx, so there an import of WaitingPlays.tsx once found
// waitingPlays.ts instead. Linux, where CI runs, tells them apart, so only this test notices.

/** The extensions Vite tries for an import that leaves them out (its resolve.extensions). */
const leftOut = /\.(?:mjs|js|mts|ts|jsx|tsx|json)$/

test("no two files share a name, ignoring case and the extension an import leaves out", () => {
  // import.meta.glob is Vite's: it lists the files that match, without loading any of them. It
  // leaves out the file it is written in.
  const files = Object.keys(import.meta.glob("/src/**/*"))
  const nameOf = (file: string) => file.toLowerCase().replace(leftOut, "")

  const sharingAName = files.filter(
    (file) => files.filter((other) => nameOf(other) === nameOf(file)).length > 1,
  )

  expect(files).toContain("/src/main.tsx")
  expect(sharingAName).toEqual([])
})
