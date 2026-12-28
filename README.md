# Board Keeper

A self-hosted web app for recording board game Plays and scores. It runs as a container image, next to a PostgreSQL database, anywhere containers run.

- Domain language: [`CONTEXT.md`](CONTEXT.md)
- Architecture decisions: [`docs/adr/`](docs/adr/)
- Scope and milestones: [`docs/roadmap.md`](docs/roadmap.md)
- Building, running and changing it: [`docs/development.md`](docs/development.md)
- What changed in each release: [`CHANGELOG.md`](CHANGELOG.md)

## Stack

**Backend:** Java 25, Spring Boot 4, Spring Modulith, Spring Security (password and passkeys), jOOQ, Flyway, PostgreSQL, built with Maven. The API is described with OpenAPI (springdoc). AI agents use Board Keeper through an MCP server, made with Spring AI's MCP server starter.

**Frontend:** a React single-page app with TypeScript and Vite, installable as a PWA.

| Purpose | Library |
|---|---|
| Navigation | React Router |
| Server data | TanStack Query |
| API types and client | openapi-typescript, openapi-fetch, openapi-react-query |
| Browser-only state | React's built-in hooks (Zustand if needed) |
| Translations | react-i18next: English (default), Dutch, Hungarian |
| Forms and validation | React Hook Form, Zod |
| Styling and components | Tailwind CSS v4, shadcn/ui (on Base UI) |
| PWA | vite-plugin-pwa |
| Tests | Vitest, React Testing Library, Mock Service Worker; Playwright end-to-end tests against the container image |
| Lint and format | ESLint, Prettier |

**Deployment:** GitHub Actions builds and tests every push and publishes the container image to GitHub Container Registry: every change on `main` as a snapshot, and every release, which is a git tag such as `1.2.3` ([ADR 0018](docs/adr/0018-releases-are-git-tags.md)). It runs as one app container (Spring Boot serves both the API and the built frontend) plus one PostgreSQL container. The repository provides the image, an example compose file and a [self-hosting guide](docs/self-hosting.md). Network access, a reverse proxy, automatic updates and scheduled backups are left to each installation. On first start, with no accounts yet, the app writes a one-time link to its log for creating the first Admin. If the only Admin forgets their password, a command run on the container writes a Reset Link for them.

**Building needs Docker**, because jOOQ code is generated from a throwaway PostgreSQL ([ADR 0007](docs/adr/0007-flyway-and-jooq-codegen-from-real-postgres.md)).

## Features

- the interface in English, Dutch and Hungarian
- the interface light or dark, or the same as the device
- Accounts with sign-in by password or passkey, created through a first-time Setup Link and through Invites
- Players, who exist with or without an Account
- a catalogue of Games, each with how its Plays are recorded by default
- recording Plays of any Game in the catalogue: competitive or Cooperative, in points or with only the winner, with Placings and shared wins
- Game Modules that bring a Game with its own score pad, Expansions, Variants, choices for each Player, tie rules, ways to win and way of playing alone, for the Games listed under [Supported Games](#supported-games)
- a start page that gets to recording a Play in one or two taps: recent Plays to play again, and the most recently played Games first
- the play history, filterable by "my plays", Game, Player and date, with editing and deleting Plays according to Permissions
- Recalculation: scoring a Play again with its Game Module as it is now, or, for an Admin, every Play of a Game at once
- statistics per Game and per Player: wins and win rates, best and average scores, average Placings, averages per row of a score pad, and Cooperative and Solo Plays on their own
- Head-to-head Records: how often one Player finished ahead of another, in all and for each Game
- installing Board Keeper as an app on a phone's home screen, with a notice when a new version is ready
- recording Plays without a connection: they wait on the device and are sent once Board Keeper can be reached
- Roles made of fine-grained Permissions, with pages for managing Roles and Accounts
- API Keys, with which scripts and AI agents use Board Keeper as an Account, and the API described in Swagger UI
- an MCP server, through which AI agents with an API Key record Plays, look up the play history and statistics, and keep the Games and Players
- Rulebooks, as Markdown files in a folder of the installation, to read and search while you play, or to have an AI agent look a rule up in; Board Keeper comes with none ([ADR 0026](docs/adr/0026-rulebooks-are-read-from-a-folder.md))
- Icons for the Games, from the same folder; a Game without one shows the first letter of its name
- Exports of the Games, Players and Plays as one file, and Imports of an Export into another Installation, for Admins
- password changes and Reset Links
- an About page with the version that is running, where its source code is, and the licence

Ideas for later versions are listed under Later in the [roadmap](docs/roadmap.md).

## Supported Games

These Games come with a Game Module of their own, which knows their score pad and scoring rules from the publisher's rulebook:

| Game | Players | Expansions | Variants | Player Setup | Solo Play |
|---|---|---|---|---|---|
| 7 Wonders (second edition) | 3–7 | Leaders, Cities | — | Wonder board and its side | — |
| 7 Wonders Duel | 2 | Pantheon, Agora | — | — | — |
| Calico | 1–4 | — | family variant | — | for score only |
| Caverna: Cave vs Cave | 1–2 | Era II: The Iron Age | with Era II, the quick start and short game variants | — | for score only |
| Hadara | 1–5 | — | NPC level, in Solo Plays | — | against the NPC |
| Harmonies | 1–4 | — | side of the personal boards, Nature's Spirit cards | — | for score only |
| Last Bastion | 1–4, Cooperative | — | difficulty | Hero | — |
| Lords of Waterdeep | 2–5, or 6 with an Expansion | Scoundrels of Skullport: Undermountain and Skullport, each on its own | — | Lord of Waterdeep | — |
| Santorini | 2–3 | Golden Fleece | — | God Power or Hero | — |
| Slay the Spire | 1–4, Cooperative | — | the Act the Play ended in, Ascension level | character | — |
| Spirit Island | 1–4, Cooperative | — (the base game only) | Adversary and its level, Scenario, thematic map | Spirit | — |
| Through the Ages: A New Story of Civilization | 2–4 | New Leaders and Wonders | full, shorter or first game | — | — |
| Wyrmspan | 1–5 | — | Automa level and Ravel Mode, in Solo Plays | — | against the Automa |

A few Games record more than points. 7 Wonders Duel records how a Play was won: on points, or by military, scientific or, with Agora, political supremacy. Through the Ages records whether a Play was won on culture points or because everyone else resigned. Santorini has no points, so its Plays are recorded with only the winner. In Last Bastion, Slay the Spire and Spirit Island the Players win or lose together against the game, one Player alone too. Slay the Spire has no points, so its Plays are recorded with only whether the group won; Spirit Island's score is optional, so its Plays start that way.

Any other Game can be added to the catalogue by hand. Its Plays are recorded by the Generic Module, with totals or only the winner, competitive or Cooperative, and with the highest or the lowest score winning.

## Licence

Copyright (C) 2026 Oliver Juhasz

Board Keeper is free software: you can redistribute it and/or modify it under the terms of the GNU Affero General Public License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any later version. It is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See [`LICENSE`](LICENSE) for the full terms.

To run a modified version for others, point its About page at your source code, as [the self-hosting guide](docs/self-hosting.md#if-you-change-board-keepers-code) describes.

The web app includes libraries under licences of their own, listed in `third-party-licenses.txt` beside it (`/third-party-licenses.txt` on a running installation). The backend's libraries keep their licence files inside their own jars.

Board Keeper is not affiliated with the publishers of the games it scores. The names of the games, and names from them such as those of Spirits and Wonders, belong to their owners and are used only to say which game a module scores.
