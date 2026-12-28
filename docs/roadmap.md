# Roadmap

Terms are defined in [`CONTEXT.md`](../CONTEXT.md). The reasons behind the bigger decisions are in [`docs/adr/`](adr/).

## v1 scope

### In v1

- Registering only through an Invite. The first Admin is created through a one-time setup link written to the log.
- Signing in with a password (with long-lived "remember me") and with passkeys.
- Roles and Permissions, with checks on individual items ("edit Plays I recorded", "edit any Play").
- Players, and Claims made through Invites.
- A catalogue of Games, added by hand. Each Game is scored by its own Game Module or by the Generic Module.
- Recording finished Plays:
  - the Setup (Expansions and Variants)
  - each Player's Player Setup, such as their Spirit or Wonder
  - Recording Mode (Points or Winner only), switchable per Play
  - Solo Plays as each module defines them
  - Cooperative Plays, with an optional group score
  - Tie-breakers (by Score Category or the recorder's choice) and shared Placings
  - Victory Types
- Editing and deleting Plays according to Permissions.
- Recalculation of a single Play, or of every Play of a Game by an Admin.
- Statistics:
  - play history, filterable by "my plays", Game, Player and date
  - a page per Game: plays, wins and win rate per Player, best and average score, average Placing, averages per Score Category
  - a page per Player: plays, wins, win rate, most-played Games
- The interface in English (default), Dutch and Hungarian.
- An installable PWA. New Plays can be recorded without a connection and are sent later.
- A container image built by CI, an example compose file and a self-hosting guide.
- The API's description and Swagger UI, open to everyone who can reach a running installation.

### Deliberately not in v1

Changing Plays without a connection, teams, unfinished plays, game nights, importing games from BoardGameGeek, signing in through an outside provider (such as Google), groups or tenants, and Game Modules loaded at runtime.

### Later

- Head-to-head records, streaks and charts.
- Signing in through an outside provider.
- Moving to Maven 4 once it is released. Its new pom format no longer needs each module to repeat its parent's version.
- OAuth for the MCP server, for assistants that accept nothing else, such as ChatGPT's connectors. Each Installation switches it on, and it is off by default; API Keys keep working at `/mcp` (ADR 0025). It will need `BOARDKEEPER_URL`, and its ADR will supersede ADR 0017. Its details are settled when it starts: how clients register, the consent page, how long a sign-in lasts, what it may do, and how an Account sees and cuts off its connected agents.
- An Export of part of the record, narrowed as the play history is: to a Game, a Player, a period or "my plays".
- A CSV view of an Export, to open in a spreadsheet. Only the JSON file can be imported.

## Milestones

| | Milestone | Contents | Learning focus |
|---|---|---|---|
| **M0** | Skeleton | Maven modules (`game-api`, `games/generic`, `app`), a Modulith structure test, Flyway with jOOQ code generation from a Testcontainers PostgreSQL, the Vite + React + TypeScript app with Tailwind and shadcn/ui served by Spring Boot, a Dockerfile, CI publishing to GHCR, and an example compose file. One page shows data from the API. | Project setup, end to end |
| **M1** | Accounts and access | Setup link, Invites, password sign-in, Roles and Permissions, Players and Claims, translation setup (en/nl/hu) | Spring Security; React forms and routing |
| **M2** | Recording with the Generic Module | Game catalogue; recording competitive and Cooperative Plays (Points or Winner only); Results and Placings; editing according to Permissions; play history | TanStack Query, generated API types, jOOQ |
| **M3** | The module contract with real games | `StandardGameModule`, Setup, Tie-breakers, solo styles; Calico, then Wyrmspan, then Harmonies | Designing a plug-in interface |
| **M4** | Statistics | Events from `plays`, statistics' own tables, the per-Game and per-Player pages | Spring Modulith events |
| **M5** | Passkeys, PWA, self-hosting guide | Passkey registration and sign-in, installing and updating the app, the guide | Spring Security passkeys; service workers |
| **M6** | More games | Hadara; 7 Wonders Duel with Pantheon and Agora (Expansions, Victory Types); 7 Wonders with Leaders and Cities (Player Setup, negative Score Categories); Spirit Island without its expansions (number Variants, a calculated group score); screens for Recalculation | Stretching the module contract |

## Settled for milestone M2

- A Play records its Game, its Players and their Results, a date without a time, an optional location as free text, and optional notes.
- Changing a Play, which means editing or deleting it, has three Permissions: for Plays you recorded, for Plays you took part in, and for any Play. A Member gets the first two.
- With the Generic Module, each Game stores how its Plays are recorded by default: competitive or Cooperative, Points or Winner only, and whether the highest or the lowest score wins. The recorder can change these for a single Play. For a tie, the recorder picks who won it or leaves the Placing shared.
- Scores are whole numbers and can be negative.
- A competitive Play recorded with only the winner has one or more winners. Nobody in it gets a Placing.
- The recorder's choice in a tie applies to first place only. Players tied further down share their Placing.
- With the Generic Module, a competitive Play needs at least two Players. A Solo Play can be recorded as Cooperative: won or lost, with an optional score. Solo Plays of competitive Games wait for the solo styles of M3.
- A Play can be dated today or earlier.
- A location is at most 100 characters, and notes at most 2000.
- The form puts whoever records the Play in as its first Player, and they can be taken out again.
- For a tie for first place, the form offers one Player or a shared win. The API also accepts several marked Players, who then share first place ahead of the others tied with them.
- Editing a Play can change everything that was entered for it, and scores it again. Its Game cannot be changed, and who recorded it and when stay as they were.
- A deleted Play is gone for good, after an "are you sure?".
- The play history is a page of its own in the navigation. The Games page stays the start page for now; this is looked at again when statistics arrive in M4.
- The history can be narrowed to "my plays" (Plays I took part in), a Game, a Player, and a period. It shows 50 Plays at a time, newest first, with a button to show more.
- M2 is delivered in three slices: the Game catalogue, recording a Play, and the play history.

## Settled for milestone M3

- A Game with a Game Module of its own appears in the catalogue by itself. It is shown under the name its module gives it in each language, and can be neither edited nor removed.
- A Game that was added by hand under the name of a module's Game is handed to that module when the module arrives. Its earlier Plays stay as recorded, with totals only, and new Plays use the module's score pad.
- A module describes its score pad: how many can play, its Variants, its Score Categories and its Tie-breakers. One general form in the frontend draws it, so adding a game needs no frontend code.
- The order of work is the describing side of the contract with Calico, then Wyrmspan, then Harmonies. Solo styles come with the first of these games that needs one.
- The form that records a Play offers adding a new Player, to Accounts that may create Players.
- Calico is scored from the publisher's rulebook (page 8): design goals, cats and buttons add up, and a tie goes to the most cat tokens, then the most button tokens, then is shared. The number of cat tokens is not on the score pad, so the form asks who won a tie. The family variant is recorded as a Variant. The beginner setup and the lower variance variant for two players change nothing about the scoring and are not recorded.
- Harmonies is scored from the publisher's rulebook (pages 7 to 10): Trees, Mountains, Fields, Buildings, Water and the Animal cards add up, and a tie goes to the most Animal cubes placed, then is shared. The number of cubes is not on the score pad, so the form asks who won a tie. The side of the Personal boards is a Variant: side A scores the River, side B the Islands. The Nature's Spirit cards are a Variant that adds a row. The paper pad's line per Animal card is one row here, for their sum.
- Wyrmspan is scored from the publisher's rulebook (page 15), its score pad and the Automa rulebook (page 5): eight rows, and a tie goes to the most visible dragons on the player mat, then is shared. The number of dragons is not on the score pad, so the form asks who won a tie.
- **Solo Plays.** A Game's module says whether it can be played alone, and how. Calico and Harmonies are played alone for score only: the Play has a total, no Placing, and is neither won nor lost. Their scenarios and suns are not recorded. Wyrmspan is played alone against the Automa: the Automa's score is a row of the score pad, the Play is won by beating it, and a tie is won. The Automa's level and Ravel Mode are Variants of Solo Plays only.
- What a module describes is called the Score Pad, after the rulebooks; it is in the glossary.
- **The form asks who won a tie only when the scores can't say.** A Game Module names its Tie-breakers. Where a Tie-breaker is something that was entered, such as the money each Player has left in a Game where money decides a tie, the module decides the tie itself and the form does not ask. The form asks only when the Game decides a tie by something that isn't recorded, such as who played the fewest cards, and only if the Players are still tied after the Tie-breakers the module can work out. The Generic Module records nothing but totals, so with it the form always asks.

## Settled for milestone M4

- **Recording a Play takes as few steps as possible from opening Board Keeper**, because that is what it is for. The start page offers the last few Plays the signed-in Player took part in to play again, each Game once with its most recent Play: one tap opens the form with the same Game, Players and choices, so only the date and the scores are left. Below them come the Games, the most recently played first, and a tap anywhere on a Game opens its form.
- The Games page stays the start page. A tap on a Game there opens the form, so its statistics are in each Game's menu instead, and the Game's name on a Play's page leads to them too. Each Player's name on the Players page leads to theirs.
- Solo Plays don't count toward win rates or average Placing. The pages of a Game and a Player show them in a section of their own: how many, the best and average score, and the wins against an automated opponent.
- A Play recorded with only the winner counts in plays, wins and win rate, and is left out of score averages and average Placing.

## Settled for milestone M5

- **A sole Admin who has forgotten their password** gets back in with a command run on the container. It writes a one-time Reset Link for the Account to the log, the way the first-time setup link is written, and stops again. Only someone who can run commands on the container can use it.
- **The frontend's code is split by page**, before the app can be installed on a phone. Each page is loaded the first time it is needed, so the first load stops growing with every new page, and after an update a browser downloads only the files that changed. The first load today is still about 270 kB compressed: most of it is the libraries the start page needs, such as React, the router and the form libraries, and the start page leads straight to the form for a Play.

- **Passkeys are an extra way to sign in.** Every Account keeps its password, so a lost phone costs nothing: sign in with the password and remove that passkey in Settings. Passkeys are added, named and removed in Settings. The sign-in page has a "Sign in with a passkey" button, and where the browser can, it also suggests passkeys in the username field. A passkey belongs to one web address, so an installation offers passkeys only once its address is set (BOARDKEEPER_URL).
- **Installing the app on a phone** uses vite-plugin-pwa, which generates the service worker (the script that keeps the app's files on the phone). A new version is announced with a Reload button; the app never reloads by itself, so a half-filled form is never lost.
- **New Plays can be recorded offline**, and are sent once there is a connection. Existing Plays can't be changed offline, so two devices never change the same Play differently. The phone gives each Play it records its UUID, and the server records a Play with a given UUID only once, so sending again after a lost answer does no harm. Offline, the form has no totals, Placings or tie questions, because the server works those out; a Play the server refuses when it is sent waits on the phone, marked for attention, until it is corrected. New Players can't be added offline. Plays wait until the Account that recorded them is signed in.

## Settled for milestone M6

- **The order of work** is Hadara, then 7 Wonders Duel, 7 Wonders and Spirit Island, and last the screens for Recalculation.
- **Rulebooks were parked** during M6, until it was clear how they get into an Installation. That is settled now: see Settled for Rulebooks.
- **Spirit Island is played without its expansions** for now: the base game's Spirits, adversaries and scenarios.
- **7 Wonders is the second edition** (2020), with the Leaders and Cities expansions of that edition.
- **Expansions and Victory Types** come with 7 Wonders Duel. A Game's module lists the Expansions a Play can be played with, and the form offers them as checkboxes, apart from the Variants; they are part of the Play's Setup. A Game that can be won in more than one way has Victory Types, and the form asks how each Play was won. A Victory Type not on points, such as a supremacy, ends the Play before anyone counts points: the form asks only for its one winner. A Play's page and the play history name the Victory Type, and a Game's statistics count its Plays by Victory Type.
- 7 Wonders Duel is scored from the publisher's rulebooks: the base game (pages 12 and 13), Pantheon (pages 7 and 10) and Agora (page 13). A Play is won by a civilian victory on points, or by military or scientific supremacy, or with Agora by political supremacy. On points, the rows of the score pads add up; a tie goes to the most points from the blue Civilian Buildings, then is shared, and both are on the pad, so the form never asks. Pantheon returns the Guilds to the box and puts Grand Temples in their place, and adds a row for its Divinities. Agora adds a row for the Senate. On the expansions' score pad, the fourth row is read as the Guilds (or the Grand Temples with Pantheon) and the fifth as the Divinities. The promotional Wonders change nothing on the pad.
- **Player Setup** comes with 7 Wonders: a Game's module lists what is chosen for each Player, such as their Wonder board and its side, and the form offers a drop-down for each in the Player's row. Every choice may be left open, so a forgotten board never stops a Play from being recorded. Where each option exists once, as each Wonder board does, two Players can't have the same one. A Play's page shows each Player's choices.
- 7 Wonders is scored from the publisher's rulebooks: the base game (page 8), Leaders (page 4) and Cities (pages 3 and 5), and their score pads. It is for three to seven players, by the box. The Wonder, Treasury, Military, blue, yellow, green and purple rows add up; Leaders adds a Leaders row and Cities a row for the black cards. Military can be negative, and so can the Treasury, because Cities counts Debts on that line. A tie goes to the most coins, then is shared; the coins are not on the score pad, and ties are rare, so the form asks who won one instead of asking everyone for their coins. The Player Setup is the Wonder board (the seven of the base game, Roma and Abu Simbel from Leaders, Byzantium and Petra from Cities, and the Manneken Pis promo) and its Day or Night side. Cities' team game and the Armada expansion are not supported.
- **Cooperative Games with modules of their own** come with Spirit Island. The module says the Game is cooperative and which Recording Mode a Play starts with. Recorded in points, the group's rows are filled in and the module works out the group's score; the form shows it as the rows are filled in.
- **A Variant can be a whole number in a range**, such as an adversary's level, and can depend on another choice of the Setup: the level is only asked once the adversary is chosen.
- Spirit Island is scored from the publisher's rulebook, without its expansions: "Scoring" on page 23 and the difficulty chart on page 28. It is cooperative, for one to four players, each with a Spirit of their own as their Player Setup. A Play starts with only whether the Spirits won, because scoring is optional. With a score, after a victory: 5 × Difficulty + 10 + 2 per Invader card left in the deck; after a defeat: 2 × Difficulty + 1 per Invader card no longer in the deck; either way, + 1 per X living Dahan and − 1 per X Blight, X being the number of players. The rulebook doesn't say how to round "per X", and no ruling could be found online, so only complete groups of X count. The Difficulty is the adversary's at its level (base level 0, or 1 to 6), plus the scenario's, plus 3 for the thematic map. The Invader cards row says which cards to count, after a win and after a loss.
- Hadara is scored from the publisher's rulebook (page 10) and its solo rules (pages 2 and 3): Colonies, Statues, Silver medals, Gold medals, Cards and Remaining coins add up, and a tie goes to the most coins left over, then is shared. The leftover coins are not on the score pad, so the form asks who won a tie. A Solo Play is played against the NPC: its score is a row of the score pad, and the Play is won by beating it. A tie is won too: the solo rules follow the normal rules, and the NPC never has coins, so it can't win a tie. The NPC's level (1 to 11, or God mode) is a Variant of Solo Plays only. Which side of the setup cards was used changes nothing about the scoring and is not recorded.
- **Recalculation** runs the Game Module over what was entered for a Play again, and replaces its Results if they came out differently. One Play is recalculated from its page, by whoever may change it. Every Play of a Game is recalculated from the Game's page, by an Admin only: the Permission for it is admin-only, so no other Role can be given it. Neither shows a preview first; afterwards, a Play's page says whether its Results changed, and a Game's page says how many Plays it went through, how many changed, and which ones the module refuses now. A refused Play keeps the Results it had, and links to its page so it can be corrected.

## Settled after M6

- **Expansions declare what they change** on the Score Pad ([ADR 0019](adr/0019-expansions-declare-what-they-change.md)). An Expansion can let more Players take part, and a Player Setup option can come with an Expansion. The form asks for the Expansions before the Players and follows them: it offers an Expansion's options only once it is ticked, and an option chosen before the Expansion was taken off stays, marked as a problem. Lowering the fewest Players, and ways of playing alone that come with an Expansion, wait for a Game that needs them. 7 Wonders' Roma and Abu Simbel come with Leaders, and Byzantium and Petra with Cities.
- **A Cooperative Game can score only a victory.** Its rows are then filled in after a victory only, and a defeat has no score.
- **A choice of a Setup can start at an option other than its first**, so its options can stay in their natural order.
- Last Bastion is scored from the publisher's rulebook: "End of the game" and "Score" on page 10, "Games with less than 4 players" and "Difficulty levels" on page 11, and the Heroes of the Power Description booklet. It is cooperative, for one to four players, each with a Hero of their own as their Player Setup. The Difficulty (Novice, Normal, Difficult or Heroic) is a Variant, Normal by default, as the rulebook suggests it for the first games. A Play starts in points, because the box has a pad of score sheets, but only a victory is scored: 5, 10, 15 or 20 points by Difficulty, + 1 per Life token, + 2 per Call to Arms token, − 3 per dead hero and − 4 per Bastion tile in the Grasp of Evil. A third tile in the Grasp of Evil loses the game, so a victory has at most two, and a dead hero never comes back, so a victory has fewer dead heroes than players.
- **A Game can have no points.** Its Score Pad has no Score Categories, so its Plays are recorded with only the winner, and the recorder can't switch them to points. The module refuses points for such a Game, and the API says so on the Score Pad (`hasPoints`), for the form and for agents.
- Santorini is recorded from the publisher's rulebook of 14 August 2016: "Winning the Game" on page 1, the God Powers on pages 2 to 4, Golden Fleece's Heroes on page 5 and "3 & 4 Players" on page 6. It has no points: a Play is won by moving up onto the third level, when the others can't move and build, or by a God Power's own win condition, so only the winner is recorded, without saying how they won. It is for two or three players; the 4-player game is played in teams, which Board Keeper doesn't have, and is not supported. Each player's God Power is their Player Setup, each card once: the thirty of the box, and with the Golden Fleece Expansion its fifteen Gods and ten Heroes, a Hero being played instead of a God Power. It is left open without God Powers, and in the Golden Fleece variant, where the Ram carries one for whoever touches it, which is not recorded. The rulebook's limits on which God Powers can be played together (the 3-player icon, Heroes in 2-player games only, Golden Fleece's banned matchups) are not checked.
- Lords of Waterdeep is scored from the publishers' rulebooks: the base game's "Final Scoring" on page 11 and its Lords on pages 20 and 21, and Scoundrels of Skullport's pages 4, 5 and 8. It is for two to five players. The two halves of Scoundrels of Skullport, Undermountain and Skullport, are Expansions of their own, and either lets six play. There is no paper score pad, so the rows follow "Final Scoring": the Victory Points on the scoring track, which can be below zero, the Adventurers (1 each), the Gold (1 per 2) and the Lord card. Skullport adds a row for Corruption, the points lost: each token costs the value of the empty space of the Corruption track farthest from −1, as page 8 and its example say; the rules reference on its back cover says "closest". A tie goes to the most Gold: the points for Gold decide it where they differ, and the recorder is asked about the rest. Each player's Lord of Waterdeep is their Player Setup: the base game's eleven, and three more with each half, which only that half offers. The faction and the long game change nothing about the scoring and are not recorded.
- **A choice of a Setup can depend on an Expansion**, as a number could already depend on a choice. It is asked only once the Expansion is ticked, and otherwise holds its default.
- Caverna: Cave vs Cave is scored from the publisher's rulebook of the Big Box edition (2021), which holds the base game, Era I, and its expansion, Era II: The Iron Age, and says no rules changed since they first came out: "Game End" on pages 6 and 9, "The Solo Game" on page 9, and the Quick Start and Short Game variants on pages 10 to 13. It is for one or two players. The rows follow the scoring pad on page 9: Era I scores the points printed on the rooms and 1 per gold; Era II, an Expansion here, scores all the rooms again, era I's too, 1 per weapon and ½ per iron and per gold, and is added to Era I. The rulebook says not to round the half points, but scores are whole numbers (see M2), so iron and gold share one row of half their number rounded down. That never reverses an order, and a tie it makes is left to the recorder, whose explanation says that the half point decides first. Otherwise a tie goes to the single most valuable room, then the next, and is then shared; the rooms are not on the pad, so the recorder is asked. With Era II, how Era I was played is a choice: played, as usual, or one of the two variants that play Era II alone, which take Era I's rows off the pad. The solo game's goal, at least 50 points, or more than 180 with Era II, can be read from the score, so a Solo Play is recorded for score only. The goods track caps gold and weapons at 19 and iron at 9, and the rows follow it.
- **A Cooperative Game can have no points**, as a competitive one could already. Its Plays are recorded with only whether the group won.
- Slay the Spire is recorded from the publisher's rulebook, version 2.30: "Winning & Losing" on page 2, "Setup" on page 4, "Ascension" on page 20 and "Act IV" on page 22. It is cooperative, for one to four players, each with a character of their own as their Player Setup, and has no points. The players choose which Act's Boss is the final one, so the Act the Play ended in is a Variant: after a victory the Act of the final Boss, and after a defeat the Act the party died in. The Ascension level, from 0 (none) to 13, is another. The unlocks, the keys, the achievements and the Daily Climb are not recorded. The Downfall expansion can come once its rulebook is available.
- Through the Ages: A New Story of Civilization is scored from the publisher's Code of Laws: "Game Flow" on page 1 and "Resign" on page 4, and from its Handbook: "End of Your First Game" on page 21 and "Shorter Game" on page 24. It is for two to four players. There is no score pad in the box, so the pad has two rows: the culture points on the track before the final scoring, and those the final scoring adds. The most culture points win, and a tie is shared. When everyone but one player has resigned, that player wins at once: a Victory Type of its own, recorded with only the winner. A player who resigns while others play on is entered with 0 in both rows. New Leaders and Wonders is one Expansion, which changes nothing on the pad; which of its parts are used is not recorded. The Handbook's two shorter ways to play, the first game for learning the rules and the shorter game of two ages, are a Variant beside the full game, which is the default: each has a final scoring of its own, whose points go in the same row. Its Peaceful Game and Global Conflicts change nothing about the final scoring and are not recorded. The first edition, A Story of Civilization, is another Game with other rules, and is not supported.

## Settled for import and export

An Installation's Games, Players and Plays can be saved as an Export, for use elsewhere, and an Export can be brought into another Installation by an Import. Importing from other apps, such as BG Stats or BoardGameGeek, is not part of this. Neither is copying a whole Installation, which is what a backup is for (ADR 0020).

- **Export and Import are for Admins only.** They share a page, "Export and import", in the account menu, which only Admins see and reach. Each has an admin-only Permission of its own, like recalculating every Play of a Game, so API Keys can do neither (ADR 0017). An Export is mostly for moving Plays to another Installation, and JSON is not for reading.
- **An Export is one JSON file** of the whole shared record, downloaded as `board-keeper-YYYY-MM-DD.json`. It holds the Games (their name, their Game Module, and a Generic Game's recording defaults), every Player (their name only) and every Play: everything entered for it, who recorded it and when, and its Results. Players and Games without Plays are in it too. It holds nothing about Accounts and no statistics (ADR 0020).
- The format allows a file that holds only some Plays, with just the Players and Games they need, so an Export can be narrowed later without changing the format.
- **Every version of the format stays importable** (ADR 0022). The file says which version of the format it uses, and which Board Keeper wrote it and when. A file of a newer format than this Installation knows is refused, with the advice to update Board Keeper first. The API's description describes the current format, and the tests keep a sample file of each older one. A Game Module's keys never change once it is released, because Exports hold them.
- **An Import keeps each Play as it was** at the source: its UUID, its Results (ADR 0021), and who recorded it and when, the recorder mapped to a Player here like everyone else in the file. A Play that is already here is skipped, never overwritten, so importing the same file twice changes nothing.
- **Before anything is written, the Admin reviews the Import.** A Game with a module of its own is matched by its module. A Generic Game is matched by its name, also to a module's Game of that name, as the catalogue does when a module arrives; its Plays keep the Generic Module and their totals. Each Player in the file is suggested to match the Player in their place in a Play that is here already, as when the same file is imported again, else the Player of the same name, else to become a new Player. The Admin can change each suggestion. A new Player needs a name that is free here, and the step asks for another where it isn't. Each Player here can be matched by at most one Player in the file, because merging duplicate Players is a feature of its own (see Settled for merging Players). The same step checks every Play with this Installation's Game Modules, lists those that would be refused, including all Plays of a Game whose module this Installation doesn't have, and says how much the Import adds, such as "43 Plays, 2 new Players, 1 new Game".
- **Confirming writes everything else at once**, or nothing if something fails part-way. The server keeps nothing between the review and confirming: the browser sends the file again with the Admin's choices, and everything is checked again. An Import can't be undone, so the page advises making a backup first.
- It is delivered in two slices: Export, then Import. Each adds a line to the changelog, and the self-hosting guide gets a section on moving Plays to another Installation. Its Backups section names `pg_dump` as the backup, and an Export as a second line of defence for the Plays: after an Import into an empty Installation, only the Accounts have to be set up again.

## Settled for end-to-end tests

Playwright tests that drive Board Keeper in a real browser, against the real backend and database. The Vitest tests check pages with the API mocked, and the backend's tests call the API without a browser, so neither shows that the two halves work together.

- **1.0.0 waits for them.** Its release was stopped before anything was published. When it is made, after the end-to-end tests, the Unreleased lines join its changelog section, the Changed and Fixed lines about a version nobody had are dropped, and the section gets the new date: that is the "Release 1.0.0" commit.
- **They cover the main journeys**, each across the frontend and the backend, and what only a real browser can do. Details of single pages stay in the Vitest tests. The journeys:
  1. signing in and out with a password;
  2. an Invite: an Admin creates it, and a new Account registers through it, claims its Player and signs in;
  3. a Reset Link: an Admin creates it, and its owner chooses a new password and signs in with it;
  4. a competitive Play of a Generic Game, then in the play history and in the Game's statistics;
  5. a Play of 7 Wonders with Leaders, Roma as a Player Setup, and a tie the recorder decides;
  6. a Cooperative Play of Spirit Island, with its group score worked out;
  7. the Players of a Play put in another order, which the Score Pad's columns and the saved Play follow;
  8. editing and deleting a Play, and a Member not offered either on someone else's Play;
  9. a Passkey added in Settings, then used to sign in;
  10. a Play recorded without a connection, which waits on the device and is sent once the connection is back, with the start page and the Games' Icons there in the meantime;
  11. an Export downloaded, and an Import of a sample Export: the review, matching its Players, confirming;
  12. switching to Hungarian, which survives a reload;
  13. the first Admin created through the Setup Link;
  14. the play history with 120 Plays: the newest 50, and "Show more" for the rest, each once and in order;
  15. an API Key created in Settings, with which an AI agent looks a rule up in a Rulebook and records a Play through the MCP server at the address the settings page shows, and the Play in the play history;
  16. switching to dark, which survives a reload, with the main pages checked by axe in dark, and Same as this device following the device as it switches;
  17. a Member finding a Game by its Icon and looking a rule up in its Rulebook: from the Game's menu, through the search to the section it is in, and on through the contents;
  18. an Admin merging a duplicate Player into another: refused for two Players of the same Play, and then a Play that moves along.
- **They run against the container image** that CI is about to publish, with PostgreSQL, through `deploy/compose.yaml` (ADR 0024): under a project name of their own, on port 8180, with `BOARD_KEEPER_IMAGE` naming the image (`board-keeper:local` unless set). Playwright's global setup starts it, and its global teardown removes it with its data.
- **A setup project starts every run.** It creates the first Admin through the Setup Link in the log (journey 13), then, through the screens, a Member who registered through an Invite, the Players Anna, Bence and Csilla, and a Generic Game, and saves how both Accounts are signed in. PostgreSQL then copies the database, and before every test the copy is put back, while the application keeps running: its connection pool replaces the connections that were cut. A trial showed it copes, so the fallbacks that were considered, emptying the tables and copying their rows back, or restarting the application after each reset, aren't needed.
- **Tests make their data through the screens**, like a person, except a lot of it at once, such as the 120 Plays of journey 14. Those are made through the API as the Admin, with request bodies typed from `api/openapi.json`.
- **Tests find elements by test id** (ADR 0023), and check text, in English, only where the text is what they test. axe checks the main page of each journey and fails on problems it calls serious or critical. The Vitest tests move to test ids in a pull request of their own, after the end-to-end tests. An ESLint rule then forbids the role, text and label queries in both.
- **They are a package of their own, `e2e/`**, beside `frontend/` and `backend/`, because they test the whole application.
- **Chromium only, at desktop size and as a Pixel 7.** Passkeys use Chromium's virtual authenticator. On the phone, the Players of journey 7 are dragged with a finger, through Chromium's DevTools protocol.
- **One worker, against one Installation.** An Installation per worker waits until a run is too slow.
- **No retries locally, one on CI.** A test that passes only when run again is a bug to fix.
- **CI runs them on every push.** It builds the image without publishing it, runs the tests against it, and publishes the same image only if they pass. When tests fail, it keeps Playwright's report with its traces.
- **The pull request also updates** `docs/development.md` (building the image, running the tests, reading a trace), `CLAUDE.md` (the command, and a test id on everything a test touches) and the README's Tests row. Tests stay out of the changelog.

## Settled for the MCP server

An MCP server lets AI agents use Board Keeper through tools, such as recording a Play or asking for a Player's statistics. It serves agents from any vendor, whether they run in an assistant's cloud or on someone's own computer ([ADR 0025](adr/0025-ai-agents-use-an-mcp-server-built-into-board-keeper.md)).

- **It is part of Board Keeper**, at `/mcp`, built with Spring AI's MCP server starter, and always on. It is stateless: every request stands alone.
- **Agents sign in with an API Key**, sent as a Bearer token, and act as its Account with the limits of ADR 0017. Only Accounts with the Permission Use API Keys can use it. A signed-in browser session gets "401 Unauthorized" there. A valid API Key keeps working at `/mcp` whatever else an Installation switches on. OAuth comes later, off by default (see Later).
- **The tools cover everything an Account may do that isn't Admin work:** who the Account is and which Player it claims, the Games with their Score Pads, the Players, the play history, a single Play, and the statistics of a Game and of a Player; previewing, recording, changing, deleting and recalculating a Play; and adding, changing and removing Games and Players. The interface's language and how the Account signs in are left out. There is one tool for each action of the API, named in the glossary's terms. It sits beside the action's controller and calls it, so it has the same checks and the same Problems. What doesn't only add, such as changing, deleting, removing and recalculating, is marked as destructive, as MCP means the word, so the agent's app can ask before it does it. When each Game was last played, which Players have an Account, the Roles and the About page are left out, because they only serve the interface.
- **Tools take ids, and give back ids and names**, because Players can be renamed and a Game has a name in each language. Each answer is the API's own, with `names` beside it, in the Account's language, falling back to English: the name each Game in it is shown under, by its id, and what each key of its Game Module is called, by the text's name, such as `calico.category.cats`. Each answer is typed JSON, and the same JSON as text for apps that read only text. A refusal carries the API's status and code, and for a Game Module's own reason the module's text: the frontend's texts for the codes aren't in the backend, and an agent understands a code such as `players.notFound`. The tools' descriptions are read by a model, not a person, so they are written in English in the code only.
- **A tie is decided through the agent.** Where the form would ask who won it, the preview names the tied Players, the agent asks, and it records the Play with the answer.
- **The agent gives a Play's date**: today in the person's own time zone unless they say otherwise. The server can't work it out, because it doesn't know where the person is.
- **The agent gives no id for a Play**; the server assigns one. A retried call may record a Play twice, which the play history shows, but never loses one, as a reused id would.
- A Play recorded through an agent is not marked as such. The Account answers for what its API Keys do, as it does for scripts.
- **The API Keys page in Settings** has a section on using Board Keeper with an AI agent: the MCP server's address, and how to send the API Key. The self-hosting guide gets a section too, which says that assistants that connect from their cloud need the Installation to be reachable from the internet.
- **Tests:** the backend's tests call every tool through the MCP Java SDK's client, with a real API Key. One end-to-end journey creates an API Key in Settings, records a Play through `/mcp`, and finds it in the play history.
- `CLAUDE.md` gets a rule: every action of the API on Games, Players, Plays and statistics that is open to non-Admins also has a tool with the same checks, added in the same pull request.
- It is delivered in three pull requests: the server with its security and the tools that only read; the tools that change something; then the section in Settings, the guide and the end-to-end journey. Each adds to the changelog's line.

## Settled for light and dark

Board Keeper can be shown light or dark. Only the web app changes: Swagger UI and `third-party-licenses.txt` stay as they are.

- **The setting is called "Light or dark"** (Dutch "Licht of donker", Hungarian "Világos vagy sötét"), and the code, texts and test ids use the same words. It is not called a mode: the glossary keeps that word away from Variants, and has the Recording Mode.
- **Three choices: Light, Dark, or Same as this device**, which is where it starts. Nobody has to choose anything, and someone whose phone is light during the day can still make Board Keeper dark at the table. Same as this device follows the device at once, for example when a phone turns dark at sunset while Board Keeper is open.
- **The choice is kept on the device, not on the Account**, unlike the language. Whether light or dark suits depends on where the device is and how it is set, not on who is reading. Kept on the device, it needs nothing from the backend, works before anyone signs in, and stays after signing out and after an update. Keeping it on the Account later stays possible.
- **It is chosen in Settings**, in a card under the language, with three radio buttons, and applies at once. The public pages, such as the sign-in page, have no control of their own: they follow what was chosen on the device, or the device itself. Other open tabs follow at their next load.
- **Nothing flashes white.** A few lines in `index.html` apply the choice before the page is first drawn, and the browser's own parts, such as scrollbars, date pickers and open drop-down lists, follow it too. The browser bar stays the dark grey of the icon, `#262626`, and so does, from now on, the screen Android shows while the installed app starts, because that screen can't depend on the choice.
- **The dark colours are shadcn/ui's own**, already in `index.css`, changed only where they are too faint to read. That was the red of a destructive button, which axe found too faint in dark as it had in light: it is one shade lighter in dark, as it is one shade darker in light. A colour of Board Keeper's own is a separate idea, for light and dark alike.
- **Colours come only from the theme's tokens**, such as `bg-background` or `text-destructive`, never fixed ones such as `bg-white`, so that every page works light and dark. `CLAUDE.md` gets this as a rule, and `docs/development.md` a sentence.
- **Tests:** Vitest tests check that a choice applies and survives a reload, and that Same as this device follows the device. Journey 16 of the end-to-end tests switches to dark and reloads, and axe checks the start page, the Score Pad of a Play, a Play's page with its "are you sure?", a Game's statistics and Settings in dark.
- It is about the interface only, so the MCP server has no tool for it, as it has none for the language.

## Settled for Rulebooks

Rulebooks let people, and above all their AI agents, look a rule up while they play. They come in three steps, the first in 1.4.0 and the other two in 1.5.0:

1. **The folder and the agents' tools.**
2. **A page to read a Rulebook on**, opened from the Game's menu and from its page, with the Rulebook's contents and a search. The form for a Play doesn't link to it, because leaving a half-filled form loses what was entered, and it needs a connection.
3. **An Icon for each Game**, `icon.png` in the Game's folder, on the start page and the Game's page. A Game without one gets a plain tile with its first letter, so that Board Keeper looks finished without any.

What was settled for them:

- **They come from a folder**, not from uploads or the database (ADR 0026). Each Game has a folder named after its Game Module's key, and every `.md` file in it is a Rulebook, with the file's name as its title. There is no settings file. What can't be used, such as a folder that no Game Module's key matches, is logged as a warning and never keeps Board Keeper from starting.
- **Only Games with a Game Module of their own** have Rulebooks.
- **Markdown only**, without pictures. Languages aren't told apart, and neither is which Expansion a Rulebook belongs to: its title says so, and an agent can translate.
- **Every signed-in Account can read them**, and so can agents with an API Key. There is no Permission for it.
- **Two pages to read them on:** one for the Game, with the search and the list of its Rulebooks, and one for each Rulebook. The search goes through all of the Game's Rulebooks at once, because whoever looks a rule up during a Play rarely knows which one it is in. Only Games that have Rulebooks lead to them.
- **Agents get three tools:** one lists a Game's Rulebooks with their contents and sizes, one searches them for words, and one reads a section or a whole Rulebook, a long one in parts. A list of contents alone isn't enough: Through the Ages explains corruption in a line of its Code of Laws that has no heading. The search answers with whole sections, for each Rulebook apart, so that one can't hide what another says.
- **There is no glossary or summary made for agents.** The contents come from the Rulebook's own headings, so they can't go out of date, and an agent is never tempted to answer from a summary instead of from the rule.
- **The server's instructions tell agents how to answer:** never from memory, but from the Rulebooks of what is on the table, which means asking which Expansions are in play. Complete rules win over a Rulebook that teaches a first game, and what the group decided itself, in a Rulebook such as `Rulings`, wins over both. The answer is short, with the passage quoted and its Rulebook and page, and it says so when the Rulebooks don't settle the question.
- **Icons are PNG pictures only**, of at most 1 MB, shown as they are. An SVG picture can hold scripts, and making large pictures smaller isn't worth a library for a handful of files that one person puts in place once. They are about the interface only, so the MCP server has no tool for them, as it has none for the language.
- **After the first release**, about ten real questions for each of a few Rulebooks are put to an agent on a running Installation, with answers checked by hand. They stay out of the repository, like the Rulebooks.

## Details to settle when a milestone starts

- **M3 and M6:** each game's exact scoring and tie-break rules, taken from its official rulebook. Online summaries disagree, for example on the order of Calico's tie-breakers and on Spirit Island's score formula.

## Settled for the limits on sign-in attempts

- **Wrong passwords are counted by username and address.** Ten for one username from one address, or fifty from that address over all usernames, mean waiting 15 minutes before a password is checked again from there. A username is never blocked everywhere: then a stranger who knows it could keep its owner out. Passwords of at least 16 characters are what stops guessing from many addresses at once.
- Signing in with a passkey, and everyone who is signed in already, is unaffected.
- The counts are kept in memory, so restarting Board Keeper clears them. The numbers are not settings.

## Settled for merging Players

For when one person is in the list twice: every Play of the duplicate moves to the Player who stays, and the duplicate is removed.

- **It is for Admins only**, through an admin-only Permission of its own (`MERGE_PLAYERS`). It changes many Plays at once, can change who may edit them, and can't be undone. So API Keys can't do it, and the MCP server has no tool for it.
- **Two Players who took part in the same Play can't be merged.** One person can't be two Players in a Play, so one of them is wrong there. The dialog lists those Plays, to be corrected first.
- **A Player with an Account always stays.** The duplicate can't have one, so two Players who both have an Account can't be merged. An open Invite for the duplicate goes with them.
- **The Player who stays keeps their name.** They can be renamed afterwards.
- **Results stay as they were.** A merge is no Recalculation (ADR 0010). Who recorded a Play moves along too, which matters for an imported Play.
- **Two limits are accepted.** A Play that still waits on a device with the duplicate in it is refused when it is sent, and has to be corrected there. An Import of an Export made before the merge brings one of the two back as a new Player, because each Player here can be matched by at most one Player in the file; they can be merged again.
