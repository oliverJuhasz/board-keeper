---
status: accepted
---

# Rulebooks are read from a folder, not kept in the database

Publishers' rulebooks are copyrighted, so Board Keeper comes with none: they are never in the repository or the container image. Whoever runs an Installation puts its Rulebooks, as Markdown files, in a folder that the container can only read, with one folder for each Game, named after its Game Module's key. Board Keeper reads them when it starts and keeps nothing of them in the database. Everything else Board Keeper stores is in the database, so this is an exception. A Rulebook is no record of what the group did: it is made outside Board Keeper, where its original stays, and it is put in place by the person who sets the Installation up, not by the people who use it.

## Considered options

- **Uploading them in Board Keeper, into the database**, as first planned during M6. Everything would stay in one place and in every backup. Rejected: it needs pages to upload, replace and remove files, and a Permission for that, all for one person who has access to the server anyway.
- **A container image of one's own**, built on Board Keeper's with the files added. Rejected: it has to be built again for every release.
- **Putting them in as Game Modules' resources.** Rejected: Game Modules are in the public repository, and are built into the image (ADR 0006).

## Consequences

- A backup of the database has no Rulebooks, and neither has an Export (ADR 0020).
- Adding or changing a Rulebook takes a restart.
- Only a Game with a Game Module of its own can have Rulebooks: the name of any other Game can change, and its id differs in each Installation.
- The Games' icons are copyrighted too, so they come from the same folders, as `icon.png`, and everything above holds for them as well.
- The tests use made-up Rulebooks and icons.
