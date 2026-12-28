# Developing Board Keeper

## What you need

- **JDK 25**
- **Node.js 24** (22.12 or later also works)
- **Docker**, running. The backend build starts a throwaway PostgreSQL to generate the jOOQ code ([ADR 0007](adr/0007-flyway-and-jooq-codegen-from-real-postgres.md)), and the tests use one too.

You don't need Maven. `./mvnw` downloads the right version itself; on Windows, use `mvnw.cmd`.

## Layout

```
api/openapi.json     the description of the API: written by the backend build, read by the frontend
backend/
  game-api/          the contract between the core and Game Modules
  games/             the Game Modules, one folder each
    generic/         the Generic Module, for Games without a module of their own
    calico/          the Game Module for Calico
    caverna-cave-vs-cave/  the Game Module for Caverna: Cave vs Cave, with Era II: The Iron Age
    hadara/          the Game Module for Hadara
    harmonies/       the Game Module for Harmonies
    last-bastion/    the Game Module for Last Bastion, a cooperative game that scores only a victory
    lords-of-waterdeep/  the Game Module for Lords of Waterdeep, with Scoundrels of Skullport
    santorini/       the Game Module for Santorini, with Golden Fleece, a game without points
    seven-wonders/   the Game Module for 7 Wonders, with Leaders and Cities
    seven-wonders-duel/  the Game Module for 7 Wonders Duel, with Pantheon and Agora
    slay-the-spire/  the Game Module for Slay the Spire, a cooperative game without points
    spirit-island/   the Game Module for Spirit Island, a cooperative game
    through-the-ages-new-story/  the Game Module for Through the Ages: A New Story of Civilization, with New Leaders and Wonders
    wyrmspan/        the Game Module for Wyrmspan
  app/               the Spring Boot application
frontend/            the React app
e2e/                 the end-to-end tests: Playwright, driving the container image in Chromium
deploy/              an example Docker Compose setup
Dockerfile           packages the built application as a container image
CHANGELOG.md         what changed in each release
```

## Everyday commands

### Run it while developing

Use two terminals. First the backend:

```bash
cd backend
```

```bash
./mvnw spring-boot:test-run
```

This starts the backend on http://localhost:8080 with a throwaway PostgreSQL in Docker, so there is nothing to configure. The database is empty on every start, apart from one Admin to sign in with: username `admin`, password `correct horse battery staple`. That Account exists only in development; `DevelopmentAccount`, in the test sources, creates it. To try the real first-time setup, add `-Dboardkeeper.development.account=false` and open the Setup Link that the backend then writes to its log. The Rulebooks are the made-up ones of the tests, for Calico; set the environment variable `BOARDKEEPER_CONTENT` to a folder of your own, outside the repository, to read others.

Then the frontend:

```bash
cd frontend
```

```bash
npm install
```

```bash
npm run dev
```

This serves the frontend on http://localhost:5173 and reloads it as you edit. Calls to `/api` are passed on to the backend. Swagger UI, for trying the API by hand, is at http://localhost:8080/swagger-ui.html.

### Check your work

| Where | Command | What it does |
|---|---|---|
| `backend/` | `./mvnw verify` | Generates the jOOQ code, compiles, and runs every test |
| `frontend/` | `npm test` | Runs the tests once (`npm run test:watch` reruns them as you edit) |
| `frontend/` | `npm run lint` | Looks for likely mistakes with ESLint |
| `frontend/` | `npm run typecheck` | Checks the TypeScript types |
| `frontend/` | `npm run format` | Reformats the code with Prettier |
| `e2e/` | `npm test` | Runs the end-to-end tests against the image `board-keeper:local`: build it first, as below |
| `e2e/` | `npm run lint`, `npm run typecheck`, `npm run format` | The same checks for the end-to-end tests |

### Build the whole application

The frontend is built first, because the backend build copies it into the jar.

```bash
cd frontend && npm ci && npm run build
```

```bash
cd backend && ./mvnw verify
```

```bash
docker build -t board-keeper:local .
```

To run that image, copy `deploy/.env.example` to `deploy/.env`, set `BOARD_KEEPER_IMAGE=board-keeper:local` in it, and run `docker compose up -d` in `deploy/`.

The image cannot be built from source inside `docker build`, because generating the jOOQ code needs Docker itself. That is why the Dockerfile packages a jar that already exists.

### Run the end-to-end tests

They drive the image built above, so build it first, after every change you want them to see. While writing tests, `./mvnw package -DskipTests` builds the jar without running the backend's tests. Then, once:

```bash
cd e2e && npm ci && npx playwright install chromium
```

And every time:

```bash
npm test
```

This starts the image with PostgreSQL on http://localhost:8180, runs every test at desktop size and as a phone, and removes it all again. A run takes a few minutes. Some ways to run fewer, or to watch:

| Command | What it does |
|---|---|
| `npm test -- tests/passkeys.spec.ts` | Runs one file (the setup project always runs first) |
| `npm test -- --project=desktop` | Runs everything at desktop size only |
| `npm test -- --headed` | Shows the browser while it works |
| `npm test -- --ui` | Opens Playwright's UI mode: pick tests, run them, and step through each one |
| `npm run report` | Opens the report of the last run |

**When a test fails**, the report has its trace: a recording of every step, with the page as it was before and after, the network requests and the console. Open it from the report, or with `npx playwright show-trace` and the path the failure prints. CI keeps the report of a failed run for two weeks, under Artifacts on the run's page.

Set `BOARD_KEEPER_IMAGE` to test another image, such as `ghcr.io/oliverjuhasz/board-keeper:snapshot`, and `BOARD_KEEPER_PORT` if 8180 is taken.

## How the parts fit together

### Two kinds of module in the backend

**Maven modules** separate the core from the Game Modules. `app` compiles against `game-api` only. Each Game Module is its own Maven module that also depends on `game-api` only, and `app` includes it at `runtime` scope. So the compiler stops the core from reaching into a Game Module, and a Game Module from reaching into the core.

**Spring Modulith modules** divide the core itself. Every package directly under `io.github.oliverjuhasz.boardkeeper` in `app` is one, such as `games`. Classes in a module's own package are its public interface. Classes in its sub-packages, such as `games.internal`, are hidden from other modules. `ModularityTests` fails the build when a module breaks this, and writes diagrams of the modules to `backend/app/target/spring-modulith-docs`.

### Each module has its own tables

The jOOQ classes for every table are generated into one shared package, so any module could, technically, query any table. `TableOwnershipTests` stops that: it lists which tables belong to which Spring Modulith module, and fails the build when a module touches a table that isn't its own. A module that needs another module's data asks that module's service, as `accounts` asks `Players` for a Player's name.

### How Game Modules are found

Game Modules are plain Java, with no Spring. The core finds them with Java's `ServiceLoader`: each module's jar names its class in `META-INF/services/io.github.oliverjuhasz.boardkeeper.gameapi.GameModule`. At startup, `GameModules` and `GameModuleTexts` check them all. The application refuses to start if two modules share an id or a key, or if one has no English text for something its score pad names.

Every module but the Generic Module brings a Game of its own. `Games.addGamesOfModules` runs at startup and puts that Game in the catalogue if it isn't there. Such a Game is shown under the name in the module's texts, and can be neither edited nor removed. If someone had already added a Game by hand under that name, it is handed to the module instead: its earlier Plays stay as the Generic Module recorded them, because every Play remembers the module that scored it.

### How a Play is recorded

1. The frontend sends `POST /api/plays` with the Game, the date, the Players, and what was entered about how it went. That last part has the same shape for every Game Module: a Recording Mode, the Setup as a value for each Variant, the scores of each Player by Score Category, and for a Cooperative Play the group's result.
2. `Plays.record`, in the `plays` module, checks what the core knows about: that the Game and the Players exist, that nobody is entered twice, and that the date is not in the future.
3. It hands the entry to the Game's Game Module: `GameModule.score(PlayEntry)` answers with an `Outcome`, or throws an `InvalidPlayException` with a reason. The core passes that on as the Problem `plays.invalidEntry`, with the reason as the name of a text: one of the module's own, such as `generic.invalid.winnerMissing`, or one of the frontend's for the reasons that are the same for every Game, such as `plays.invalid.tooFewPlayers`.
4. The Play is stored with both what was entered and what the module calculated ([ADR 0010](adr/0010-stored-results-recalculated-on-request.md)). The parts whose names belong to the Game Module, the Setup and the scores by Score Category, are kept in `jsonb` columns; `JsonColumns` converts them to and from Java maps.

`Outcome` is a `sealed` interface with two records, `Competitive` and `Cooperative`. Sealed means the compiler knows these are the only two kinds, so the `switch` in `Plays.record` must handle both and needs no `default`.

`PlayRepository` reads a Play together with its Results in one query, using jOOQ's `multiset`.

**Working out a Play before it is recorded.** `POST /api/plays/preview` runs the same scoring and stores nothing. The form calls it while it is filled in, to show the totals and Placings, and to learn whether first place is a tie that the scores cannot decide. The answer names the Players of such a tie in `tieForRecorder`; only then does the form ask who won. So the rules for totals and ties live in the Game Module alone, and the frontend repeats none of them.

**Recalculating a Play.** A Play's Results stay as its Game Module worked them out when it was recorded, until someone asks for a Recalculation ([ADR 0010](adr/0010-stored-results-recalculated-on-request.md)). `POST /api/plays/{id}/recalculation` builds the `PlayEntry` again from what is stored, scores it with the module the Play remembers, and replaces the Results only if they came out differently; the answer says whether they did (`changed`). It may be asked by whoever may change the Play. `POST /api/plays/recalculation?gameId=…` does the same for every Play of a Game, and needs `RECALCULATE_PLAYS`. A Play the module refuses now keeps its Results: for one Play the answer is the module's Problem, and for a whole Game the refused Plays are listed with their reasons, and the rest are recalculated anyway. A Play whose Results changed publishes `PlayChanged`, so the statistics catch up as they do after an edit.

**Merging two Players.** `POST /api/players/{id}/merge` puts one Player in the place of a duplicate in every Play and removes the duplicate; `GET` on the same address says beforehand how many Plays would move, and which Plays have both Players and so stand in the way. `PlayerMerges` does it in the `plays` module, because the `players` module knows nothing about Plays. It first locks both Players' rows (`Players.lock`, "select … for update" in SQL). Recording a Play has to wait for that lock, because of the foreign key from a Result to its Player, so no Play can appear between the check and the move. Results stay as they were, and each Play that moved publishes `PlayChanged` for the statistics. Whether the duplicate has an Account is left to the database: its foreign key refuses the removal, and the whole merge is rolled back.

### How the play history is paged

`GET /api/plays` answers with one page of Plays and, if there are more, a `next`. Asking again with `after=<that next>` gives the following page. `next` names the last Play of the page (its day and its id), and the next page starts right after that Play. `PlayRepository.findPage` does this with jOOQ's `seek`, which becomes `where (played_on, id) < (?, ?)` in SQL.

The other way to page, "skip the first 50 rows" (`offset`), gets slower the further you go, and shows a Play twice or skips one when Plays are added or deleted between two requests.

In the frontend, `PlaysPage.tsx` uses TanStack Query's `useInfiniteQuery`, which keeps the pages fetched so far and fetches the next one on "Show more". The filters are kept in the page's address (`/plays?game=…&mine=1`) with React Router's `useSearchParams`, so a filtered list can be bookmarked and survives a reload.

### How statistics keep up with the Plays

The `stats` module works out statistics from a copy of the Plays in tables of its own, `stats_play` and `stats_result`, and never reads the `plays` module's tables (ADR 0011). It keeps the copy up to date from events:

1. `Plays.record`, `change` and `delete`, and a merge of two Players, publish `PlayRecorded`, `PlayChanged` and `PlayDeleted` with Spring's `ApplicationEventPublisher`. An event carries only the Play's id.
2. Spring Modulith stores each event in the `event_publication` table, in the same transaction as the Play. If that transaction is rolled back, the event goes with it.
3. Once the transaction is committed, `StatsUpdater`'s methods marked `@ApplicationModuleListener` run, on a thread of their own and in a new transaction. Each asks `Plays.find` for the Play as it is now and copies it, or removes the copy when the Play is gone. Then Spring Modulith deletes the event.
4. An event left behind, because the application stopped before its listener finished or the listener failed, is handed to the listener again at the next start (`spring.modulith.events.republish-outstanding-events-on-restart`).

So a listener can see an event twice, and two listeners can run at once. Copying the Play as it is, rather than applying what the event says changed, gives the same result however often it runs; a PostgreSQL advisory lock stops two listeners for the same Play from overtaking each other. The statistics are a moment behind a Play that was just saved.

**Rebuilding the copy.** When `stats_play` is empty and Plays exist, `StatsStartup` fills it from every Play at startup. That happens the first time the application starts with the module, and whenever the copy is emptied on purpose: to change the shape of the statistics tables, add a migration that changes them and empties `stats_play` (its results go with it).

**Testing.** Because the listeners run on other threads, a test that records a Play and then reads statistics waits for them with Awaitility, which retries an assertion until it holds: see `StatsApiTests`.

**The pages.** `GET /api/stats/games/{id}` and `GET /api/stats/players/{id}` feed the pages at `/games/<id>` and `/players/<id>` in `frontend/src/features/stats/`. The tables they share are in `StatsTables.tsx`: a Game's page has a row for each Player, a Player's page a row for each Game. On a phone too narrow for every column the table scrolls sideways, with the first column held in place.

### End-to-end tests

The tests in `e2e/` use Board Keeper as a person does: in Chromium, against the container image that CI is about to publish, with its PostgreSQL ([ADR 0024](adr/0024-end-to-end-tests-run-against-the-container-image.md)). They cover the main journeys listed in the [roadmap](roadmap.md#settled-for-end-to-end-tests), and what only a real browser can do, such as Passkeys, recording without a connection and dragging Players into another order. What one page shows in every case stays in the frontend's Vitest tests, which are much quicker.

**The Installation.** `support/global-setup.ts` starts it with `deploy/compose.yaml`, under the project name `board-keeper-e2e`, and `support/global-teardown.ts` removes it with its data. A second compose file, `support/rulebooks.yaml`, adds the folder with the made-up Rulebooks of the backend's tests, the way a self-hoster adds theirs. Nothing in the image is there for the tests, so the first Admin comes from the real Setup Link in the log. `support/installation.ts` holds everything that runs `docker compose`.

**The setup project** (`tests/installation.setup.ts`) runs before every other test. It creates the first Admin through the Setup Link, then, through the screens, the Players Anna, Bence and Csilla, the Member Erik, who registers through an Invite, and the Generic Game Azul. It saves how the Admin and the Member are signed in under `e2e/.auth/`: their cookies, which Playwright calls a "storage state". It leaves out what Board Keeper keeps on the device, such as its copy of who is signed in, so that every test starts like a phone that has just signed in rather than one used during the setup. Then PostgreSQL copies the database, while the application is stopped for a moment. `support/cast.ts` names all of them.

**Every test starts from that copy.** The `freshDatabase` fixture in `support/fixtures.ts` drops the database and creates it again from the copy before each test, in about a second, while the application keeps running. Its connection pool replaces the connections that were cut, once it checks them, so the fixture waits half a second for that. Sessions live in the database ([ADR 0013](adr/0013-sessions-in-postgresql.md)), so a saved storage state still signs in after every restore, and a test may sign out, change a password or delete anything: the next test gets it all back. Because there is one database, tests run one at a time.

**Writing a test.** Import `test` and `expect` from `support/fixtures.ts`, not from `@playwright/test`. A test starts as the Admin; `test.use({ storageState: MEMBER.state })` makes it start as the Member, and `SIGNED_OUT` signed out. The fixtures a test can ask for:

- `pageAs(storageState)`: a second browser, as another Account or signed out, for a journey with two people in it, such as an Invite;
- `api`: requests to the API as the Admin, typed from `api/openapi.json` (`npm run generate:api`), only for making a lot of data at once, such as the 120 Plays of the play history. Everything else is made through the screens.

`support/playForm.ts` has the steps of the form for a Play that many tests share, and `expectAccessible(page)` in `support/accessibility.ts` checks a page with axe, which looks for what makes it hard to use with a screen reader or a keyboard, or hard to read. Each journey checks its main pages, and fails on what axe calls serious or critical.

**Finding elements** is the same as in the frontend's tests: see the next section.

**Waiting.** Every `expect` on a locator, such as `toHaveText`, retries until it holds or five seconds pass, so a test never sleeps. Where the page itself must be loaded again, as for statistics, which catch up a moment after a Play is recorded, wrap the steps in `expect(async () => { … }).toPass()`. What the app keeps on the device is saved at most once a second, so a test that goes offline first waits, with `expect.poll`, until localStorage holds what it needs (`tests/offline.spec.ts`).

**Chromium only.** The `desktop` and `phone` projects (a Pixel 7) both run Chromium. Passkeys use its built-in pretend authenticator, and a finger drag on the phone is sent through its DevTools protocol, the interface its developer tools use; both are Chromium features.

### Finding elements in tests

Both the frontend's tests and the end-to-end tests find what they work with by its `data-testid` ([ADR 0023](adr/0023-tests-find-elements-by-test-id.md)), never by its role, text, label or CSS. An ESLint rule in each refuses the queries that do, such as `getByRole` and `getByText`. So an element a test touches needs a test id:

- Name it in kebab-case, in the glossary's terms, for what it is rather than where it is: `score-pad`, `player-row`, `save-play`. Every page's heading is `page-title`, and the line under it `page-description`; a form's message from the server is `problem`, and the message under a field `field-error`.
- Repeated items share one id and are told apart by what is in them, such as the row of the Player Anna. Where the item has no text of its own, such as a radio button, its id names it: Variants, Expansions and Score Categories by their key (`variant-difficulty-normal`, `expansion-leaders`, `score-cats`), a Role's Permissions by theirs (`permission-CREATE_PLAYS`), and the answers to a tie by the Player's name (`tie-winner-Anna`).
- The building blocks in `frontend/src/components/` take a `testId`, or pass `data-testid` on to their input. A field's hint is `<its test id>-hint`, and a radio button `<its question's test id>-<its value>`.

A test then checks what a person sees, in English, where that is the point: a Player's Placing, a total. Where what a screen reader is told is the point, as for a button that shows only an icon, it checks that with `toHaveAccessibleName`.

**In the frontend's tests**, `page` and `inside`, in `src/test/queries.ts`, stand in for Testing Library's `screen` and `within`. They add `getByTestIdWith` and its `find` and `query` variants, which pick one of the elements sharing an id by its text: `page.getByTestIdWith("player-row", "Anna")`. They are a custom query, made with Testing Library's `buildQueries`. `src/test/playForm.ts` finds the fields of the form for a Play: a Player's row, a field of the score pad by Player and Score Category (`scoreField("Anna", "cats")`), the foot of the pad, and an option of a drop-down by its value.

**In the end-to-end tests**, Playwright's locators do the same with `getByTestId` and `filter`: `page.getByTestId("player-row").filter({ hasText: "Anna" })`.

### Exports and Imports

The `exports` module makes an Export, the file of an Installation's Games, Players and Plays (ADR 0020), and imports one into another Installation (ADR 0021). It has no tables of its own: it reads and writes through `Games`, `Players` and `Plays`. The page, `frontend/src/features/exports/`, and the endpoints are for Admins only, through the admin-only Permissions `EXPORT` and `IMPORT`, so API Keys can't use them (ADR 0017).

**The format.** `Export` and the records inside it are the file. `GET /api/export` answers with one, so `api/openapi.json` describes the current format. `Export.FORMAT` is its version, and every version stays importable (ADR 0022):

- A new field that may be absent needs nothing more. An older Board Keeper ignores fields it doesn't know.
- Renaming or removing a field, changing what one means, or making an optional one required is a change an older Board Keeper can't read. Raise `Export.FORMAT`, keep a way to turn a file of each older version into the current records, and add a sample file of the new version to the tests.
- A Game Module's keys are in every file, which is one reason they never change (see "Adding a Game Module").

**Everything at one moment.** `Exports.export` reads the Games, the Players and the Plays in one read-only transaction with the isolation level `REPEATABLE_READ`. PostgreSQL then shows every query of the transaction the database as it was at the first one, so a Play recorded meanwhile can't name a Player that the file lacks.

**Downloading.** The frontend asks for the Export with `parseAs: "blob"`, which keeps the answer as the file it is, and hands it to the browser through a link with a `download` attribute (`ExportCard.tsx`). The server's `Content-Disposition` header names the file.

**Importing** takes two requests, and the server keeps nothing between them: the browser reads the file and sends it with each. `POST /api/import/review` says what the Import would do; `POST /api/import` does it, with the Admin's choice of who each of the file's Players is. `Imports` works the file out the same way for both:

1. It checks that the file is an Export of a format it reads, and whole: every Play names Games and Players the file has (`imports.notAnExport`, `imports.formatTooNew`, `imports.fileBroken`).
2. It matches each Game. A Game with a module of its own goes to that module's Game here; a Generic Game goes to the Game of its name, also a module's Game of that name in any language (`Games.findByName`), or becomes a new Game. A Game whose module isn't installed here goes nowhere, and its Plays are refused.
3. It skips the Plays that are here already, by id, and has `Plays.checkCopy` check the others with their Game Module. A Play the module refuses is listed, with the module's reason.

The Import then adds the new Players and Games and has `Plays.copy` store each Play as it was: its id, its Results, and who recorded it and when. `copy` publishes `PlayRecorded`, so the statistics take in imported Plays like recorded ones. All of it is one transaction: if anything fails, nothing has changed.

The tests import `backend/app/src/test/resources/exports/format-1.json`, the sample file of the first version of the format (`ImportApiTests`).

### Changing the database

1. Add a file to `backend/app/src/main/resources/db/migration`, named `V<next number>__<what_it_does>.sql`, with two underscores after the number. Never edit a migration that has been applied to a real database.
2. Build. The build applies every migration to a throwaway PostgreSQL and regenerates the jOOQ classes into `backend/app/target/generated-sources/jooq`. In an IDE, reload the Maven project or run "Generate Sources".
3. Use the regenerated classes, starting from `Tables`.
4. For a new table, add it to `TableOwnershipTests` under the module that owns it.

### Changing the API

`api/openapi.json` describes the API, and the frontend's TypeScript types are generated from it. A backend test fails when that file no longer matches the real API, so the two cannot drift apart unnoticed.

1. Change the controller.
2. In `backend/`, run `./mvnw verify -Dboardkeeper.openapi.update=true` to rewrite `api/openapi.json`.
3. Commit the file along with your change.
4. In `frontend/`, `npm run generate:api` regenerates `src/api/schema.d.ts`. It also runs by itself before `npm run dev` and `npm run build`. TypeScript then reports every place in the frontend that has to follow the change.

### Versions of the API

Programs that people wrote themselves must survive an update of Board Keeper, so the API has versions ([ADR 0027](adr/0027-programs-name-the-api-version-in-a-header.md)). A program names the one it was written for in a header, `API-Version: 1`; without the header it gets version 1. There is only version 1 so far. The frontend leaves the header out.

This is Spring MVC's own API versioning, new in Spring Framework 7, and the `spring.mvc.apiversion` lines in `application.properties` are all it takes. A controller method without a version serves every version. A version that Board Keeper doesn't have is refused with "400 Bad Request" and the code `request.unknownApiVersion`.

**Is the change breaking?** Ask it for everything an API Key can use:

- Not breaking: a new address, a new optional field in a request, a new field in an answer, a new Game Module, or a new key, code or Permission. Just make the change.
- Breaking: removing or renaming an address or a field, changing what one means, or requiring a field that was optional. Give the change a new version.

What an API Key can't use, such as signing in and Admin work, has no such promise: change it as you like.

**Adding a version.** Leave the method as it is, and put the new one beside it with a `version`:

```java
@GetMapping("/{id}")
PlayResponse show(@PathVariable UUID id) { ... }

@GetMapping(path = "/{id}", version = "2+")
PlayResponseV2 showV2(@PathVariable UUID id) { ... }
```

The method that names a version wins over the one that doesn't, and the `+` makes it serve later versions as well. Requests for version 1, and those without the header, still reach the first method. All other addresses answer to version 2 by themselves. The API's description can hold each address and method only once, so how to describe both versions has to be settled then.

**Deprecating the old version.** The same pull request that adds a version deprecates the one before it, in three places:

- In the answers: a bean of Spring's `StandardApiVersionDeprecationHandler`, with the old version and the date in it, sends the `Deprecation` header (RFC 9745) with every answer to a request for that version. It can add a link to what changed.
- In the API's description: `@Deprecated` on the old controller method, which Swagger UI then shows crossed out.
- In the changelog, under Deprecated: what replaces it, and that a release with a new first number will take it away.

A deprecated version keeps working as before until that release.

**Tests.** `ApiVersionTests` has a made-up controller with two versions.

### Signing in, Permissions and errors

**Sessions.** Signing in creates a session, stored in PostgreSQL by Spring Session ([ADR 0013](adr/0013-sessions-in-postgresql.md)), and the browser gets a `SESSION` cookie. The session holds only the Account's id. On every API request, `AccountRefreshFilter` loads the Account and its Permissions afresh, so a change of Roles or a disabled Account takes effect at once. `SecurityConfiguration` in the `accounts` module holds the rules: which addresses are open, and that everything else under `/api` needs a signed-in Account.

**Limits on sign-in attempts.** `SignInLimits` counts wrong passwords in memory, for each username at each address and for each address, and `SessionController` asks it before a password is checked. The address is `request.getRemoteAddr()`, which Tomcat takes from `X-Forwarded-For` (`server.forward-headers-strategy=native`). It trusts that header only from private addresses, such as a proxy's on the same network, and of the addresses in it takes the last one that isn't private. In the backend's tests all requests come from 127.0.0.1; `TestBrowser.at` gives a browser another address.

**Forged requests (CSRF).** The server hands out a token in the `XSRF-TOKEN` cookie, and the frontend sends it back in the `X-XSRF-TOKEN` header on every request that changes something; `frontend/src/api/client.ts` does this for all API calls. Another website can make a browser send Board Keeper's cookies, but cannot read them to fill in the header.

**Who is acting.** A controller method gets the signed-in Account by declaring a parameter:

```java
@PutMapping("/language")
void setLanguage(@AuthenticationPrincipal CurrentAccount account, @RequestBody LanguageRequest body) { ... }
```

**Guarding a method with a Permission.** Put `@RequiresPermission` on it. Anyone without the Permission gets "403 Forbidden":

```java
@PostMapping
@RequiresPermission(Permission.CREATE_PLAYERS)
PlayerResponse create(@Valid @RequestBody CreatePlayerRequest body) { ... }
```

To add a Permission, add it to the `Permission` enum and to `frontend/src/features/roles/permissions.ts`, regenerate `api/openapi.json`, and add its name to the three translation files. The Admin Role gets it automatically. In the frontend, `useCan()` tells whether the signed-in Account holds a Permission, for showing or hiding what needs it.

**Permissions that depend on the item.** Whether an Account may change a Play depends on the Play: there is a Permission for Plays you recorded, one for Plays you took part in, and one for any Play. An annotation on the method cannot decide that, because it runs before the Play is known. So the service decides: `Plays.mayChange(play, account)` holds the rule, and `Plays.change` and `Plays.delete` throw `Problem.forbidden` when it says no. The API tells the frontend the outcome for each Play as `canChange`, so the rule lives in one place and the frontend does not repeat it.

**Admin-only Permissions.** Managing Roles, Accounts and Invites belongs to the Admin Role alone ([ADR 0015](adr/0015-admin-powers-are-admin-only.md)), and so do recalculating every Play of a Game and merging Players. In `Permission`, these are marked `adminOnly`. They are checked like any other Permission, with `@RequiresPermission`, but no other Role can hold them: `RoleAdministration` refuses, and `RoleRepository` ignores such a row even if the database has one.

**One-time links.** An Invite or a Reset Link is a link with a random token in it. The token is shown once, when the Invite is created; the database keeps only a hash of it (`LinkTokens`), so reading the database does not give anyone a usable link. `Invites` and `RegistrationController` show the pattern.

**Reporting an error.** Throw a `Problem` with a code. The backend never writes the message; the frontend has a text for every code, under `problems` in the translation files:

```java
throw Problem.conflict("players.nameTaken");
```

`Problem.conflict` answers "409 Conflict", `Problem.notFound` "404 Not Found", `Problem.forbidden` "403 Forbidden", and `Problem.unprocessable` "422 Unprocessable Content", for a request that is well-formed but asks for something that breaks a rule.

Rules on a request's fields are annotations such as `@Size(min = 16)` on the request record, checked because the parameter is marked `@Valid`. The frontend's forms check the same rules first, with Zod, so the person sees the message next to the field without a round trip.

**Tests.** `TestBrowser` calls the API as a browser would: it keeps cookies between requests and sends the CSRF token. `TestAccounts` creates Accounts, and `TestDatabase.empty()` clears the database between tests that make several requests. A test that only needs "someone is signed in" can use `@WithMockUser` instead.

### Passkeys

A passkey signs in with a phone, computer or security key instead of the password; every Account keeps its password too. Spring Security's WebAuthn support (`spring-security-webauthn`, with the WebAuthn4J library underneath) does the cryptography. The `accounts` module uses it in endpoints of its own, like signing in with a password, rather than Spring Security's ready-made filters and pages: `Passkeys` holds the logic and `PasskeyController` the endpoints.

Adding a passkey and signing in with one each take two requests. The first asks the server for options with a random challenge, which wait in the session. The browser converts them (`PublicKeyCredential.parseCreationOptionsFromJSON` or `parseRequestOptionsFromJSON`), asks the device, and sends its answer back as JSON (`toJSON()`). The server checks that answer against its own challenge. Signing in with a passkey then starts the same session as a password does. Spring Security keeps the passkeys in two tables of its own, `user_entities` and `user_credentials` (V13), which jOOQ leaves out like Spring Session's.

A passkey belongs to one web address, so Board Keeper offers passkeys only when `boardkeeper.url` (the `BOARDKEEPER_URL` environment variable) says where it is reached. `GET /api/session` answers whether it does (`passkeys`). While developing, the address is Vite's, `http://localhost:5173` (set in `backend/app/src/test/resources/config/application.properties`), so passkeys work through `npm run dev`, not on Spring Boot's own port. Browsers allow plain http only on `localhost`.

**Tests.** `TestPhone` is a pretend phone that makes and uses passkeys with real keys, from WebAuthn4J's emulated authenticator; `PasskeyTests` shows it at work. In the frontend, the tests stand in for the browser's `PublicKeyCredential` and `navigator.credentials` (`passkeys.test.tsx`). To try passkeys in Chromium without a phone, its developer tools can add a virtual authenticator (More tools, WebAuthn).

### API Keys

An API Key lets a program, such as a script or an AI agent, use the API as one Account, without signing in ([ADR 0017](adr/0017-api-keys-instead-of-oauth.md)). Its owner creates it on the settings page, which shows it once; the database keeps only its hash, as for a one-time link. Using API Keys needs the Permission `USE_API_KEYS`, which the Admin Role has and no other Role starts with.

A program sends the API Key in a header, `Authorization: Bearer bk_…`. `ApiKeyFilter` reads it, `ApiKeys.check` finds its Account, and the request then acts as that Account, with the Permissions it holds at that moment minus the Admin-only ones. Controllers get it as the usual `@AuthenticationPrincipal CurrentAccount`, so nothing else has to know about API Keys. What sets such a request apart:

- **No session.** The filter puts the Account into the request's security context and nowhere else, so the request creates no session. If it also carries a session cookie, the API Key wins, and an API Key that isn't accepted is refused without falling back to the session.
- **No CSRF token.** The token guards against a browser sending cookies on another website's behalf. A browser never adds an `Authorization` header by itself, so `SecurityConfiguration` leaves requests with an API Key out of the CSRF check. Only a header that starts with `Bearer bk_` counts; any other `Authorization` header, such as one from a reverse proxy, is left alone.
- **No signing in.** A rule in `SecurityConfiguration` refuses API Keys at every address about signing in: signing in and out, registering, Reset Links, and changing the password, passkeys or API Keys. `ApiKeyAuthentication`, the kind of authentication the filter creates, is how the rule tells such a request apart.

Creating an API Key is confirmed with the password or a passkey, because an API Key outlives the session it was made in. The passkey's options come from `POST /api/account/api-keys/passkey-options` and wait in the session apart from those for signing in (`Passkeys.startConfirming` and `confirm`). Disabling an Account deletes its API Keys; changing its password doesn't.

To try the API with an API Key, create one on the settings page and send it along:

```bash
curl -H "Authorization: Bearer bk_..." http://localhost:8080/api/session
```

```bash
curl -X POST -H "Authorization: Bearer bk_..." -H "Content-Type: application/json" -d '{"name": "Zsófi"}' http://localhost:8080/api/players
```

`GET /api/session` tells a program which Account it acts as and what it may do. In Swagger UI, the **Authorize** button takes an API Key and sends it with every "Try it out"; `ApiDocumentationConfiguration` declares it. A program should also name the version of the API it was written for, with `API-Version: 1`: see "Versions of the API".

**Tests.** `ApiKeyTests` sends requests as a script would: only the header, without cookies or a CSRF token.

### The MCP server

AI agents use Board Keeper through the MCP server at `/mcp` ([ADR 0025](adr/0025-ai-agents-use-an-mcp-server-built-into-board-keeper.md)). MCP, the Model Context Protocol, is how an AI app such as Claude or ChatGPT finds out what a server offers and uses it: the app connects, asks for the list of tools, puts their names and descriptions in front of the model, and calls the one the model picks. Each message is one JSON-RPC 2.0 request in an HTTP `POST`, and each answer is JSON.

**Spring AI** provides the server, through its starter `spring-ai-starter-mcp-server-webmvc`, which builds on the MCP Java SDK. Board Keeper uses only that part of Spring AI: it never calls a language model, and needs no model's API key. The settings are in `application.properties`:

- **Stateless.** Every request stands alone, and the server keeps no session for an agent, just as a request with an API Key creates none. So the server can't ask the person anything in the middle of a tool call (MCP's "elicitation"): where the form would ask who won a tie, the preview names the tied Players, and the agent asks.
- **On the request's own thread.** In a servlet application, Spring AI runs a tool on the thread that handles the request. Spring Security keeps the signed-in Account for that thread, so a tool finds it with `CurrentAccount.ofThisRequest()`, and `@RequiresPermission` works as it does on a controller.
- **Tools only.** MCP also has resources and prompts, which every client supports less well.

**Security.** `/mcp` is outside `/api`, so `SecurityConfiguration` has a filter chain of its own for it, checked before the API's. It takes an API Key and nothing else: it doesn't even read a signed-in browser's session, so a request without an API Key gets "401 Unauthorized" with `WWW-Authenticate: Bearer`, which tells an agent to send one. With no cookie that counts, it needs no CSRF token. `ApiKeyFilter` reads the API Key at `/mcp` as it does under `/api`, and the frontend's fallback leaves `/mcp` alone, so a `GET` there is "405 Method Not Allowed" rather than the app's page.

**The tools** are methods marked `@McpTool`, in a `*Tools` class beside the controller whose actions they offer, such as `PlayTools` beside `PlayController`. A tool calls the controller's method, so it has the same checks and the same Problems, and the same answer:

```java
@McpTool(
        name = "show_play",
        title = "Show a Play",
        description = "One Play with everything entered for it and its Results ...",
        annotations = @McpAnnotations(readOnlyHint = true, destructiveHint = false, openWorldHint = false))
PlayAnswer showPlay(@McpToolParam(description = "The Play's id") UUID playId) {
    CurrentAccount account = CurrentAccount.ofThisRequest().orElseThrow();
    PlayResponse play = controller.get(account, playId);
    return new PlayAnswer(play, names(List.of(play), account));
}
```

- **The name and the description** are what the model reads to choose a tool, so they say plainly what it does, in the glossary's terms. They are in English in the code only: a model reads them, not a person. The server's instructions, which an agent's app hands to the model on connecting, are in `McpServerDescription`.
- **The parameters** become the tool's input schema, a JSON Schema that Spring AI's generator writes from their types; `@McpToolParam` describes each one and says whether it is required. Their names are the Java names, which the compiler keeps (`-parameters`, set by Spring Boot's parent).
- **The hints** tell the agent's app what a tool does, so that it can ask the person before calling one: `readOnlyHint` for a tool that only reads, and `destructiveHint` for one that does more than add, as changing, deleting and removing do; `idempotentHint` says that calling it twice does no more than once. Spring AI's defaults are the cautious ones, so a tool that only reads or adds says that it isn't destructive.
- **What a tool takes.** Simple values are parameters of their own: `create_player` takes a `name`. A tool that takes a whole Play takes it as `PlayInput`, a record of its own beside the API's `NewPlayRequest`, for two reasons. An agent gives no id for a Play, so a retried call can't lose a Play to a reused id (the roadmap says why). And Spring AI's schema generator makes every field with a `@Schema` description a required one, while `@McpToolParam(required = false)` on a record's field leaves it optional. The tool turns the input into the API's request and calls the controller with it.
- **The checks of a request body.** Spring MVC checks a `@Valid` request body on its way in from HTTP, which a tool's call never takes. So a controller that tools call is marked `@Validated`: Spring then checks a `@Valid` parameter on every call to it, through a proxy, as it checks `@RequiresPermission`. A tool's call that breaks a rule is refused like the API's request, with `request.invalid` and the fields, such as `{"field": "location", "code": "size"}`. Before any of this, the MCP Java SDK checks the arguments against the tool's input schema, and refuses what doesn't fit, such as a missing required argument, with a message of its own.
- **The answer** is a record: the API's answer, and `names` beside it, which `Games.names` fills in the Account's language. In it, each Game's id gives the name the Game is shown under, and every text of the Game Modules in the answer gives itself, by its name, such as `calico.category.cats`. The agent then knows what to call everything without asking again.

**How a tool is called.** Spring AI can find `@McpTool` methods and call them by itself, but its scanner is switched off: called its way, a refused tool answers with the exception's message, and an answer goes out either as JSON or as text. So `McpTools`, in the `mcp` module, finds the methods itself, describes each with Spring AI's parts, and leaves calling them to `ToolCalls`:

- An answer goes out twice: as JSON (`structuredContent`) for the agent's program, and as the same JSON in text, for agents that read only text. It comes without an output schema: the API's answers leave out what has no value, and the SDK would hold such an answer against a schema generated from its type.
- A refusal is an answer marked as an error, so the model reads it and can put things right: `{"status": 404, "code": "plays.notFound"}`, the same status and code as the API's, and for a broken rule the fields, as the API lists them. For a Game Module's refusal it adds the module's text for the reason, in the Account's language (`reasonText`). The frontend's texts for the codes aren't in the backend, and an agent understands the codes.

**On the settings page**, under the API Keys, `McpServerAddress` shows the MCP server's address to copy, made from the page's own address, and says how to send an API Key with it. Only an Account that may use API Keys sees it.

**Trying it.** Create an API Key on the settings page, then ask for the list of tools:

```bash
curl -X POST -H "Authorization: Bearer bk_..." -H "Content-Type: application/json" -H "Accept: application/json, text/event-stream" -d '{"jsonrpc": "2.0", "id": 1, "method": "tools/list"}' http://localhost:8080/mcp
```

Or connect an MCP client to `http://localhost:8080/mcp`, with the API Key in an `Authorization: Bearer` header, as Claude Code does with `claude mcp add --transport http board-keeper http://localhost:8080/mcp --header "Authorization: Bearer bk_..."`.

**Recording a Play** takes an agent three tools, as it takes the form three steps. `describe_score_pad` tells it the keys of the Game's Score Categories, Variants, Expansions, Player Setup and Victory Types. `preview_play` works out the totals and Placings, which the agent shows the person, and names in `tieForRecorder` the Players of a tie the scores can't decide, which the agent asks the person about. `record_play` then records the Play, with the winner of such a tie marked. The date comes from the agent, which knows the person's day better than the server does.

**Looking a rule up** takes one of three tools: `list_rulebooks` gives the titles and contents of a Game's Rulebooks, or without a Game only the titles of all there are, `search_rulebooks` finds passages, and `read_rulebook` reads a section or everything. `list_rulebooks` is the one tool that doesn't pass on the API's answer as it is: it gives the contents as an indented list of keys, because the API's list of sections would take an agent about five times as many tokens. How to answer from Rulebooks is in the server's instructions. Keep those short: an agent's app may cut them, and `McpServerTests` holds them to 2,048 characters. The next section, Rulebooks, says how they are read and searched.

**Tests.** A test marked `@AgentTest` runs the application on a port of its own, where `TestAgent`, the MCP Java SDK's own client, connects with an API Key as an agent's app does. `TestAccounts.apiKey` gives an Account an API Key, and `TestAgent.answer` and `refusal` call a tool and read what it answered. `McpServerTests` tests the server itself; each module's tools are tested beside its API, as in `PlayToolsTests`. Journey 15 of the end-to-end tests (`e2e/tests/ai-agent.spec.ts`) goes the whole way: an API Key created in Settings, a rule looked up and a Play recorded at the address shown there, and the Play in the play history.

### Rulebooks

The `rulebooks` module reads a folder instead of the database ([ADR 0026](adr/0026-rulebooks-are-read-from-a-folder.md)), and has no tables. [The self-hosting guide](self-hosting.md#rulebooks) says what the folder looks like; the setting `boardkeeper.content` says where it is. `GameFolders`, in the `games` module, looks through it once, when the application starts, and tells which files belong to which Game; `RulebookFolder` reads the Rulebooks among them. What can't be used is left out with a warning in the log. Nothing in the folder may keep Board Keeper from starting.

- **Reading the Markdown.** `Rulebook` divides a text into sections with [commonmark-java](https://github.com/commonmark/commonmark-java), a parser for CommonMark, the standard for Markdown. A regular expression could find most headings, but not tell a heading from a `#` inside a block of code. A section's key is the id that links in the text use for its heading, as on GitHub, so `[Setup](#setup)` in a Rulebook leads to the section `setup`. Its page is the last `<a id="page-…"></a>` before it. The text itself is passed on as it is.
- **Searching.** `RulebookSearch` keeps an index of each Game's Rulebooks in memory, made with [Lucene](https://lucene.apache.org/), the search library inside Elasticsearch. It finds passages with any of the words, also in another form ("resigning" for "resign", in English only), and puts the best match first: a rare word counts for more than a common one, a word in the heading for more than one in the text, and a short passage for more than a long one. A passage is what stands between two headings, and a very long one is cut. Every Rulebook is searched on its own, so that a teaching guide that says much about something can't push out the complete rules. PostgreSQL can search texts too, but the Rulebooks aren't in it.
- **Which Games have any** comes from `GET /api/rulebooks`. It is not part of a Game in `GET /api/games`, because the `games` module doesn't know about Rulebooks: `rulebooks` depends on `games`, not the other way round. The frontend asks it through `useHasRulebooks()`, to offer Rulebooks only where there are some.
- **The pages** are in `frontend/src/features/rulebooks/`. The text arrives as Markdown, and `RulebookText` draws it with [react-markdown](https://github.com/remarkjs/react-markdown), which makes React elements of it, each of a component of ours. It never puts HTML from a text into the page, so a Rulebook can't bring in scripts or styles. Two small plugins in `rulebookMarkdown.ts` add what Rulebooks need: the marks of printed pages and `<br>`, and an id for each heading. The ids are the section keys the API gives, not worked out a second time, so a link always finds its section.
- **Tests** use the made-up Rulebooks in `backend/app/src/test/resources/content`. The tests of the pages, in `rulebooks.test.tsx`, make up their own. Never add text from a real rulebook, there or anywhere else in the repository: it is copyrighted, and every branch is public.

### Icons of the Games

A Game's Icon is the `icon.png` in its folder, the same one its Rulebooks are in. `GameIcons`, in the `games` module, reads them when the application starts and keeps them in memory. It takes only what starts like a PNG picture, whatever the file is called, so that nothing else is ever served as one.

A Game in `GET /api/games` with an Icon has an `iconVersion`, made from the picture's content, and `GameIcon` in the frontend asks for the picture with it: `/api/games/<id>/icon?version=<iconVersion>`. Asked for that way, the picture may be kept by the browser for good, as the files under `assets/` are. So the start page asks the server for each Icon only once, still shows them without a connection, and shows a new picture at once, because that has another address. An Icon that can't be loaded gives way to the letter.

The made-up Icon in the tests' folder was drawn for them. Never add a picture from a real game to the repository, for the same reason as a real rulebook.

### Forms in the frontend

A form is described once with Zod, which gives both the checks and the TypeScript type, and run by React Hook Form. `frontend/src/features/session/SignInPage.tsx` is the example to copy. `TextField` draws a labelled input with its hint and error; `FormProblem` shows why the server refused a submission.

`frontend/src/features/plays/` is the example of a bigger form. It is drawn from the score pad of the Game's Game Module: the Variants become choices and the Score Categories the rows of a pad, and what each is called comes from the module's texts. Its rules and what it sends are in `playForm.ts`, apart from the page, so they can be tested without drawing anything. `usePlayPreview.ts` asks the server how the Play would end, a moment after the recorder stops typing. The form itself, `PlayEntryForm.tsx`, is used by two pages: one records a new Play and one edits an existing Play. Each page says what the form starts with and where the result is sent. It uses three more parts of React Hook Form and Zod:

- `useFieldArray` for the list of Players, where rows are added, removed, and put in another order with its `move`. The order is kept with the Play (`entry_order`), and the pad's columns follow it;
- `useWatch` to redraw when a field changes that others depend on, such as the Recording Mode;
- Zod's `superRefine` for rules that involve several fields, such as "a competitive Play needs two Players".

### The installable app

Board Keeper can be installed as an app, on a phone's home screen for example. `vite-plugin-pwa` (configured in `frontend/vite.config.ts`) adds two files to the build:

- `manifest.webmanifest`, the app's name, colours and icons, which a browser reads to offer "Install" or "Add to Home Screen". Spring Boot serves it as `application/manifest+json` (`FrontendResourceConfiguration`).
- `sw.js`, a service worker: a script the browser runs apart from the page. It keeps every file of the build on the device and serves them from there, so the app opens without waiting for the network, and opens at all without one (it then says it can't reach Board Keeper). Calls to `/api` always go to the server. Workbox, Google's service worker library, does the work.

**Updates.** A browser looks for a new `sw.js` whenever a page of the app is opened, and an open app asks every hour too. A new version is fetched in the background, but the app goes on with the old one until the person presses Reload in the notice (`frontend/src/routes/UpdateNotice.tsx`), so nothing they are doing is lost. `index.html` and `sw.js` are served with "check with the server on every use"; the files under `assets/` carry a hash of their content in their names and are cached for good.

**Icons.** `frontend/public/` holds the icons in the favicon's design: `icon-192.png` and `icon-512.png` with rounded corners; `icon-maskable-512.png`, which fills the square and keeps the pips in the middle circle of 80%, for Android to cut into its own shape; and `apple-touch-icon.png` (180 by 180, no transparency) for an iPhone's home screen. To change the design, draw all four again at these sizes.

**Trying it.** The service worker is part of the production build only: `npm run dev` has none, so changes show at once. Build the frontend, then the backend, and open Spring Boot's own port (8080); a browser allows service workers on `localhost` and on https addresses. In Chromium's developer tools, the Application tab shows the manifest, the service worker and the files it keeps, and can go offline or skip waiting.

### Recording without a connection

New Plays can be recorded without a connection; existing Plays can't be changed then, so two devices never change the same Play differently.

- **The Play's id comes from the device.** The form gives each new Play a UUID of version 7 (`frontend/src/lib/uuid.ts`), which starts with the time like the database's own, and sends it with the Play. The server records a Play once per id: the same id from the same Account gives back the Play already recorded (`Plays.record`), so sending again after a lost answer does no harm.
- **What the form needs is kept on the device.** TanStack Query's persistence (`frontend/src/api/persistence.ts`) saves part of its cache in localStorage and reads it back when the app starts: who is signed in, the Games, the Players, the Game Modules with their texts, and the recent Plays. Who is signed in is only kept while someone is: the cache is saved at most once a second, and a kept "signed out" would send a page loaded right after signing in back to the sign-in page. What one version of the app kept is thrown away by any other: the cache's `buster` is the commit the frontend was built from (`__APP_VERSION__`, which `vite.config.ts` writes into the code). A new version's answers can have another shape, and it can bring other Game Modules, which the app otherwise loads only once; so the first start after an update loads everything again. Without a connection, a query with nothing kept doesn't fail: it pauses, and `QueryState` says so. TanStack Query learns about the connection from the browser's online and offline events; `queryClient.ts` also asks the browser when the app starts.
- **A Play that can't be sent waits on the device** (`waitingPlaysStore.ts`), when the device is offline or the server doesn't answer. The form then neither shows totals nor asks about a tie (`onUnreachable` in `PlayEntryForm`). The start page lists what waits.
- **Sending** (`useSendWaitingPlays`, used in `AppLayout`) happens when the app starts, when the device comes back online, and every minute while something waits, for the Account that recorded it only. Before sending, it asks the server how the Play ends: a tie only the recorder can decide, or a refusal, leaves the Play waiting for them, and opening it from the start page fills in the form again (`/plays/new?waiting=<id>`).

To try it, use the production build on Spring Boot's own port, as for the installable app, and the developer tools' "Offline" switch (Network or Application tab).

### Adding a page

Give the page an address in `frontend/src/router.tsx`, with `lazy` like the pages already there, not with `element`. The build then puts the page's code into a file of its own, which the browser loads the first time the page is shown. `npm run build` lists the files and their sizes.

React Router's `ScrollRestoration`, in `AppLayout`, starts every page at its top, or at the element that the address names after a `#`, and returns to where the page was scrolled to when going back. A page that changes its own address, as the filters of the play history do, passes `preventScrollReset: true` to stay where it is.

In tests, `renderApp` loads every page before a test file's first test, so a test doesn't spend its waiting time on compiling a page. It also gives each test a router of its own, made from fresh route objects (`appRoutes()`), because React Router keeps what it loaded for a page on the page's route object. After a test follows a link, the page it came from stays on screen until the next page's code has loaded, so the test should wait for something only the next page shows. The start page and the form for a Play, for example, have the same heading.

### Building blocks for pages

New pages are put together from these, in `frontend/src/components/`. `frontend/src/features/roles/RolesPage.tsx` uses most of them and is a good page to copy.

| Component | What it is for |
|---|---|
| `PageHeader` | A page's title, a line about it, and optionally an Icon and a button |
| `GameIcon` (in `features/games/`) | A Game's Icon, or the first letter of its name, to stand beside the name |
| `QueryState` | Placeholder rows while data loads, a message if loading failed |
| `ActionsMenu` | The "…" menu at the end of a table row |
| `ConfirmDialog` | "Are you sure?" before something that can't be undone |
| `LinkDialog` | Creating a one-time link and showing it to copy |
| `LinkButton` | A link to another page that looks like a button |
| `QuietLink` | A link in text or a table, such as a name that leads to its statistics, with a faint underline |
| `SortableList`, `SortableItem` | A list whose items can be put in another order, by dragging a handle or from the keyboard, as the Players of a Play are. It uses dnd-kit (`@dnd-kit/react`); `sortableListsCanBeUsed()` in `src/test/sortable.ts` lets a test move its items from the keyboard |
| `TextField`, `TextAreaField`, `CheckboxField`, `RadioField`, `SelectField` | A labelled input, text box, checkbox, set of a few choices, or drop-down of many, with hint and error |
| `FormProblem` | Why the server refused a submission |
| `PageMessage` | A page that only has something to say |

The components in `components/ui/` are shadcn/ui's, added with its command line tool. Leave those as generated where possible, and build on top of them.

**Dialogs** are opened from the page's state and taken off the page when they close, as in `PlayersPage`. Closing one should give focus back to whatever opened it, so that someone using the keyboard carries on from there. Base UI, which the dialogs are built on, does this by itself, except when a field in the dialog has `autoFocus`. Base UI then notes that field as what had focus before, and it is gone once the dialog has closed. Such a dialog takes a `finalFocus` with the button that opens it, as `PlayerNameDialog` does. A dialog opened from an `ActionsMenu` needs none: focus goes back to the menu's button. Keep `autoFocus` rather than switching to Base UI's `initialFocus`: Base UI moves focus a moment later, and a phone may then not bring up its keyboard.

### Texts and translations

Every text the user sees comes from a translation file, in English, Dutch and Hungarian. There are two kinds.

**The frontend's own texts** are in `frontend/src/i18n/locales/en.json`, `nl.json` and `hu.json`. To add one:

1. Add it to all three files under the same name, such as `games.empty`. A test fails when the files don't have the same names.
2. Use it in a component:

```tsx
const { t } = useTranslation()
return <p>{t("games.empty")}</p>
```

TypeScript knows the names from `en.json`, so a misspelt name does not compile.

**A Game Module's texts** are in the module itself, in `i18n/<key>_en.properties`, `_nl` and `_hu`, saved as UTF-8. Every name starts with the module's key, such as `calico.name`; "Adding a Game Module" below lists the names a module needs. English is required; a text missing in Dutch or Hungarian is shown in English, and the backend logs a warning at startup. The frontend loads these texts from `/api/game-modules/texts/{language}` through the `useGameModuleTexts` hook, in `frontend/src/features/games/`.

**Which language is shown:** the one chosen with the switcher, which the browser remembers; otherwise the browser's own language; otherwise English. `frontend/src/i18n/index.ts` sets this up. The backend's list of languages is the `Language` enum.

Names that people type in, such as a Player's or a Game's, are never translated.

### Adding a user-interface component

shadcn/ui components are not a library you import. Their source is copied into the project, where you can read and change it:

```bash
npx shadcn@latest add dialog
```

This writes `frontend/src/components/ui/dialog.tsx`. Run `npm run format` afterwards.

### Naming files in the frontend

A file named in PascalCase holds the component it is named after, such as `WaitingPlays.tsx`. A store, which keeps data outside React, on the device or in memory, and tells components when it changes, ends in `Store`: `waitingPlaysStore.ts` keeps the Plays that `WaitingPlays.tsx` shows.

No two files may have the same name apart from case and the extension an import leaves out. Windows and macOS treat such names as one, and there an import can find the wrong file, while Linux, where CI runs, never notices. `frontend/src/fileNames.test.ts` fails when two files clash.

### Light and dark

Board Keeper is shown light, dark, or the same as the device, as chosen in Settings and kept on the device (`frontend/src/lib/lightOrDark.ts`). The page is dark while its `<html>` element has the class `dark`.

Every colour comes from the variables in `frontend/src/index.css`, light under `:root` and dark under `.dark`, which Tailwind knows by names such as `bg-background`, `text-muted-foreground`, `border-border` and `text-destructive`. A page that uses only those names needs no work of its own to be dark. A fixed colour, such as `bg-white` or `text-red-600`, stays the same in dark, where it is then usually hard to read. Where something must look different in dark, Tailwind's `dark:` variant applies a class only then, as shadcn/ui's components do (`dark:bg-destructive/20`).

The choice is applied twice: by a short script in `index.html`, before the page is first drawn, so that it never flashes white on its way to dark; and by `followLightOrDark()` once the app runs, which also follows the device when it switches. Keep the two in step: a test in `lightOrDark.test.ts` runs the script from `index.html` and checks that both agree. Journey 16 of the end-to-end tests checks the main pages with axe in dark.

### Adding a Game Module

`backend/games/calico` is the example to copy; `backend/games/harmonies` shows a Variant that is a choice, and rows that a Variant swaps; `backend/games/wyrmspan` shows a Game played alone against an automated opponent; `backend/games/hadara` shows a choice with many options, which the form offers as a drop-down instead of radio buttons once there are more than five; `backend/games/seven-wonders-duel` shows Expansions and a Game that can be won in more than one way; `backend/games/seven-wonders` shows a Player Setup and rows that can be negative; `backend/games/spirit-island` shows a cooperative Game whose module works out the group's score, and Variants that are numbers or depend on another choice; `backend/games/last-bastion` shows a cooperative Game that scores only a victory, and a choice whose default isn't its first option; `backend/games/lords-of-waterdeep` shows Expansions that let more Players take part and bring options to the Player Setup, and a Tie-breaker that decides part of a tie before the recorder is asked; `backend/games/santorini` shows a Game without points, whose Plays are recorded with only the winner; `backend/games/slay-the-spire` shows a cooperative Game without points; `backend/games/caverna-cave-vs-cave` shows a choice that comes with an Expansion and takes rows off the pad. A module has three parts: an identity, a description of its Game's score pad, and its texts.

1. Copy `backend/games/calico` to `backend/games/<key>` and rename the artifact to `game-<key>`.
2. Give the module a newly generated UUID. It is stored with every Play, so it never changes afterwards ([ADR 0012](adr/0012-game-module-uuid-and-key.md)).
3. Name the module's class in its `META-INF/services` file.
4. Describe the Game in `scorePad()`: how many can play, its Expansions and Variants, the rows of its score pad as Score Categories, its Tie-breakers, the ways it can be won, if there is more than one, and its Player Setup, if each Player chooses something. Take all of it from the Game's official rulebook, and say in the class's Javadoc where each rule comes from.
5. Extend `StandardGameModule` if the Game is scored the usual way: every Player adds up the rows of the pad and the highest total wins. The scoring then follows from the description, and there is no `score` to write. A Game that works differently implements `GameModule` itself, as the Generic Module does. Its `score` must depend on the entry alone, because a Recalculation runs it again over the stored entry.
6. Add `i18n/<key>_en.properties`, and the same for `nl` and `hu`. English needs a text for everything the score pad names, or the application refuses to start:

   | Text | For |
   |---|---|
   | `<key>.name` | the Game, as the catalogue lists it |
   | `<key>.expansion.<expansion>` | an Expansion |
   | `<key>.variant.<variant>` | a Variant; `<key>.variant.<variant>.hint` adds a line under it, and is optional |
   | `<key>.variant.<variant>.<option>` | each option of a Variant that is a choice; for a Variant that is a number, a name for one number, such as `.0` for "Base level", is optional |
   | `<key>.category.<category>` | a row of the score pad; a cooperative Game may name a row differently after a win and a loss with `.won` and `.lost` |
   | `<key>.victoryType.<victoryType>` | a way to win the Game |
   | `<key>.playerSetup.<choice>` | a choice of the Player Setup, such as a Wonder board |
   | `<key>.playerSetup.<choice>.<option>` | each option of such a choice |
   | `<key>.tie` | how the Game decides a tie, when the recorder is asked who won one |
   | `<key>.invalid.<reason>` | a reason of the module's own for refusing an entry |

7. Test the module with plain unit tests, as `CalicoGameModuleTests` does. A Game Module needs no Spring and no database. Use a scoring example from the rulebook as one of the tests.
8. Register it in three places: as a `<module>` and under `<dependencyManagement>` in `backend/pom.xml`, and as a `runtime` dependency in `backend/app/pom.xml`.

Nothing else changes. When the application next starts, the Game is in the catalogue, and the frontend draws its form from the description.

**Keys never change.** Once a module is released, the keys in its score pad never change and are never removed. That covers its Score Categories, Expansions, Variants and their options, Victory Types, and Player Setup choices and their options. Every stored Play holds them, and so does every Export, and a file someone keeps can't be migrated. If a key really must change, the module keeps accepting the old one, so that a Recalculation or an Import still understands the Plays that use it.

**Solo Plays.** Give the score pad a `Solo` if the Game can be played alone, and make its minimum one Player. `Solo.forScoreOnly()` records a total and nothing else: such a Play has no Placing and is neither won nor lost. `Solo.againstOpponent(row, tieWins)` adds a row for the opponent's score, which must be marked `notCounted()` and `inSoloPlaysOnly()`; the Player wins by beating it. Variants that only apply when playing alone, such as the Automa's level, are marked `inSoloPlaysOnly()` too, and the form shows them only for a Play of one.

**Expansions.** List the Expansions a Play can be played with. In a Play's Setup each is `"true"` or `"false"` under its key, next to the Variants, and the form offers them as checkboxes, before the Players. What an Expansion changes is declared on the pad, never checked in code of the module's own, so that the form can follow it while the Setup is chosen ([ADR 0019](adr/0019-expansions-declare-what-they-change.md)):

- A row that an Expansion adds is `onlyWhen("pantheon", Expansion.WITH)`, and a row it takes away is `onlyWhen("pantheon", Expansion.WITHOUT)`. `onlyWhen` names a Variant or an Expansion alike.
- An Expansion that lets more Players take part says how many: `new Expansion("skullport").allowingUpTo(6)`. The most Players a Play can have is then the highest of the pad's own maximum and those of the Expansions it is played with.
- A Player Setup option that comes with an Expansion is marked on its choice: `.onlyWith("leaders", List.of("roma", "abuSimbel"))`. The form offers it only once the Expansion is ticked, and keeps it, marked as a problem, if the Expansion is taken off afterwards. `StandardGameModule` and `CooperativeGameModule` refuse it in a Play without the Expansion (`needsExpansion`).

**Games without points.** A Game that is won by a move rather than by counting anything, such as Santorini, makes its score pad with `ScorePad.winnerOnly(...)`. The pad has no Score Categories, so its Plays are recorded with only the winner: the form doesn't offer points, and `StandardGameModule` refuses them (`noPoints`). The API says so on the pad, as `hasPoints`. A win is shared only by a tie, and nobody can tie without points, so such a Play has one winner: in the form, ticking a Player as winner unticks the one before, and `StandardGameModule` refuses a second (`oneWinnerOnly`).

**Ways to win.** A Game that can be won in more than one way lists its Victory Types, the usual one first. `VictoryType.onPoints(key)` is decided by the score pad. `VictoryType.outright(key)` ends the Play before anyone counts points, such as a supremacy in 7 Wonders Duel: the form then takes the pad away and asks for the one winner, unticking the one before when another is ticked, and the Play is recorded like one with only the winner. A Victory Type can depend on the Setup through `onlyWhen`, as political supremacy depends on Agora. A Play of such a Game always says how it was won, except a Solo Play, which has no Victory Type. A Game's statistics count its Plays by Victory Type.

**The default of a Variant.** A switch is off unless it says otherwise, a number starts at its lowest, and a choice at its first option. Where another option is the usual one, name it with `byDefault`, so that the options can stay in their natural order: `new Variant.Choice("difficulty", List.of("novice", "normal", "difficult", "heroic")).byDefault("normal")`.

**Variants that are numbers, or depend on another choice.** `new Variant.Range(key, min, max)` is a whole number, such as an adversary's level from 0 to 6; the form offers its numbers, under the names the texts give them. A number or a choice can depend on the Setup with `onlyWhen`, as Spirit Island's level of England is only chosen once England is the adversary, and how Cave vs Cave's era I was played only once Era II is ticked: the form shows it then, and only then is it sent. Otherwise it holds its default, so the rows that depend on it are on the pad as usual. A Variant can depend on an Expansion or on a Variant that is always chosen, but not on one that depends on the Setup itself, so that what a Variant holds never hangs on a chain of others.

**Cooperative Games.** Make the score pad with `ScorePad.cooperative(...)` and extend `CooperativeGameModule`. The Players win or lose together; the pad's rows are the group's, entered once for the Play when it is recorded in points, and `groupScore` works out the group's score from them. The pad says which Recording Mode a Play starts with: Spirit Island's starts with only won or lost, because its rulebook calls scoring optional. A Game that scores only a victory, such as Last Bastion, marks its rows `onlyAfterVictory()`: the form shows them once "The group won" is chosen, and a defeat recorded in points has no rows and no score. A Game without points, such as Slay the Spire, has no rows at all and starts with `WINNER_ONLY`: only whether the group won is recorded, and there is no `groupScore` to write.

**Player Setup.** List what is chosen for each Player, such as their Wonder board and its side, as `PlayerSetupChoice`s. The form shows a drop-down for each in every Player's row, and a choice can be left open. Mark a choice `eachOptionOncePerPlay()` where each option exists once, as each Wonder board does: the form greys out what another Player has, and the module refuses a Play that gives two Players the same option. Name a choice so that it can't be mistaken for a row of the pad: 7 Wonders has a "Wonder" row, so its choice is the "Wonder board". The form offers the options in the order they are listed in, unless the choice is marked `inAlphabeticalOrder()`, as every choice that is a list of names is, such as Santorini's God Powers or the Wonder boards of 7 Wonders: names are easier to look through in the alphabetical order of their texts, which differs between languages. A choice whose order means something, such as a Wonder board's Day and Night sides, isn't marked. The API says so on the choice, as `alphabetical`.

**Ties.** List as `tieBreakers` the Tie-breakers that can be worked out from what is entered. Set `recorderDecidesTies` when the Game decides what is left by something that is not on the pad; the form then asks the recorder who won, and shows `<key>.tie` as the explanation. Calico is such a Game: its first Tie-breaker is the number of cat tokens, and the pad only has the cats' points.

**Reasons for refusing an entry.** `StandardGameModule` refuses what is wrong in the same way for every Game, such as too few Players or a value a row doesn't allow. Those are the `Standard` reasons of `InvalidPlayException`, and the frontend has their texts, under `plays.invalid` in its translation files. A module only writes texts for reasons of its own.

### The licence

Board Keeper is under the AGPL, version 3 or later ([ADR 0016](adr/0016-agpl-licence.md)). Two parts of the build come from that.

**The links to the source code.** The AGPL asks whoever runs a changed copy for others to offer them its source, so the About page links to the repository and to the commit the running version was built from. The addresses are the `boardkeeper.source.*` settings, which `SourceCode` in the `about` module holds, so that a changed copy can point them at its own code. `GET /api/about` fills in the commit and the version. "The About page" below says where those come from.

**The licences of the libraries.** The libraries' licences ask for their notices to go along with every copy, and minifying the web app throws away the comments that held them. A small Vite plugin, `frontend/vite-plugins/thirdPartyLicenses.ts`, writes the licence of every package in the build into `third-party-licenses.txt`. It finds the packages the JavaScript imports by itself; a package that reaches the browser another way, such as through a stylesheet, is named in `vite.config.ts`, so add it there. The backend's libraries go into the jar, and the image, as their own unchanged jars, with whatever licence files they carry.

### The About page

`AboutPage.tsx`, in `frontend/src/features/about/`, shows which version is running. Everything it knows about that comes from `GET /api/about`.

**The version comes from git** ([ADR 0018](adr/0018-releases-are-git-tags.md)). While the backend is built, `git-commit-id-maven-plugin` writes what git knows into `git.properties`: the commit and its time, whether files were changed since, the tags on the commit, and the newest release before it with the number of commits in between. Spring Boot reads the file into a `GitProperties` bean, and `Build`, in the `about` module, decides from it: a commit with a tag such as `1.2.3` is that release, and anything else is a Snapshot. The plugin records nothing else, because by default it would also write who built the jar, on which machine, and their e-mail address, into a jar that gets published. A build from a copy without Git doesn't know its version, and the page says so.

While developing, the page shows a Snapshot, "with uncommitted changes" as soon as a file differs from the commit. To see it as a release, commit your work, tag the commit (`git tag 9.9.9`), start the backend again, and delete the tag afterwards (`git tag -d 9.9.9`). Don't push such a tag.

**The app on the device** knows the commit it was built from too: `__APP_VERSION__`, which `vite.config.ts` writes into the code. When it isn't the server's, the server was updated and the device still has the app as it was, so the page says so and offers to reload. `reloadIntoNewestVersion`, in `frontend/src/lib/appUpdate.ts`, asks the service worker for the new version and reloads the page once that has taken over. `npm run dev` and the backend each read the commit when they start, so while developing the line can also show after a commit, until both are started again.

## Releases

A release is a git tag such as `1.2.3` on a commit on `main` ([ADR 0018](adr/0018-releases-are-git-tags.md)). No file holds the version: the build reads it from git, and the `0-SNAPSHOT` in the poms never changes.

### What a version number says

A guideline, not a promise:

| Part | Goes up when |
|---|---|
| The first, as from 1.4.0 to 2.0.0 | Someone who runs Board Keeper, or a script that uses its API, has to do something when updating: a setting was renamed, or a version of the API that scripts may still use was taken away. |
| The second, as from 1.4.0 to 1.5.0 | There is something new, such as a feature or a Game Module. |
| The third, as from 1.4.0 to 1.4.1 | It only fixes things. |

### The changelog

`CHANGELOG.md` follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/). Every pull request that changes something a person who uses or runs Board Keeper would notice adds a line under `## [Unreleased]`, below one of the headings Added, Changed, Deprecated, Removed, Fixed and Security. Write it in English, in the terms of `CONTEXT.md`. Refactoring, tests and internal docs stay out.

### Making a release

1. In `CHANGELOG.md`, rename `## [Unreleased]` to the version and the day, such as `## [1.2.3] - 2026-12-02`, and put a new, empty `## [Unreleased]` above it. At the bottom of the file, give the release a link, and point `[unreleased]` at what comes after it:

   ```markdown
   [unreleased]: https://github.com/oliverJuhasz/board-keeper/compare/1.2.3...HEAD
   [1.2.3]: https://github.com/oliverJuhasz/board-keeper/compare/1.2.2...1.2.3
   ```

   The first release has nothing to be compared with, so its link is `https://github.com/oliverJuhasz/board-keeper/releases/tag/1.0.0`.

2. Check what the release will say:

   ```bash
   .github/scripts/release-notes.sh 1.2.3
   ```

3. Commit that as "Release 1.2.3" and bring it to `main`.
4. On GitHub, under **Actions**, choose **Release** and press **Run workflow**, with the branch `main`. It tags the newest commit on `main` with the newest version in the changelog, and starts CI for that tag. It refuses if that version is released already, or if there are still lines under Unreleased.

   With git at hand, pushing the tag yourself does the same:

   ```bash
   git tag 1.2.3
   ```

   ```bash
   git push origin 1.2.3
   ```

Don't use **Draft a new release** on GitHub: it creates the GitHub Release at once, before anything is built and tested, and CI then fails when it wants to create that release itself.

CI then checks that the tag is on a commit on `main` and that the changelog has a section for it, and stops if not. Otherwise it builds and tests as always, makes sure the build found its version, publishes the image as `1.2.3` and `latest`, and creates a GitHub Release with the changelog's section as its text.

The image that was published as `sha-…` when the commit reached `main` was built before the tag was there, so it goes on calling itself a Snapshot. It holds the same code as the release.

If CI fails for the tag, there is no GitHub Release yet, because that comes last. Fix what was wrong on `main` and press **Run workflow** again, which moves the tag to the fix. With git, take the tag away and tag anew:

```bash
git push --delete origin 1.2.3
```

```bash
git tag -d 1.2.3
```

## Continuous integration

`.github/workflows/ci.yml` runs on every push. It checks, tests and builds the frontend, then builds and tests the backend. A second job then builds the container image and runs the end-to-end tests against that image; if they fail, it keeps their report. It runs twice at the same time, once for each processor the image supports: `amd64` (Intel and AMD) and `arm64` (64-bit ARM), each on a GitHub machine that has it. Both package the same jar, because Java code runs on any processor; the image differs in the Java and the Linux it brings along.

Only when both have passed does a third job publish the image to GitHub Container Registry as `ghcr.io/oliverjuhasz/board-keeper`: from `main` tagged `sha-<commit>` and `snapshot`, and for a release tagged with its version and `latest`. It is published as one image: a tag stands for a list with an image for each processor, and Docker picks the one for the machine it runs on. A last job creates the GitHub Release; it is apart so that only that job may write to the repository.

`.github/workflows/release.yml` runs only when someone presses its button, and makes a release: see [Making a release](#making-a-release).

## Tooling notes

- **TypeScript is held at 5.9.** The tools that generate the API types (openapi-typescript) and lint TypeScript (typescript-eslint) do not support TypeScript 7 yet.
- **jOOQ code generation uses three Maven plugins** in `backend/app/pom.xml`: one starts PostgreSQL with Testcontainers, Flyway's applies the migrations, and jOOQ's generates the code. A single plugin that does all three exists (`testcontainers-jooq-codegen-maven-plugin`), but its last release was in April 2024 and it is built against Flyway 9 and Testcontainers 1.19.
