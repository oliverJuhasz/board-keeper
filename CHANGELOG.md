# Changelog

All notable changes to Board Keeper are recorded here, newest first: what someone who uses Board Keeper, or runs it, would notice.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/). [`docs/development.md`](docs/development.md#releases) says what each part of a version number means, and how a release is made.

## [Unreleased]

### Added

- Head-to-head Records. A Player's page shows, for each Player they played against, how often they finished ahead, behind or tied, and each name leads to a page with the two Players' record in every Game. Finishing ahead means the better Placing, not always a win. Cooperative Plays don't count. The API has them at `/api/stats/players/{playerId}/against/{opponentId}` and in a Player's statistics, and AI agents get them with the new tool `head_to_head_record`.

## [1.6.0] - 2026-12-28

### Added

- Images for 64-bit ARM (`arm64`), such as a Raspberry Pi 4 or 5 with a 64-bit system, beside those for Intel and AMD. They have the same name and tags, and Docker picks the right one by itself.
- Versions of the API, so that a script keeps working when Board Keeper is updated. A script names the version it was written for in a header, `API-Version: 1`; without it, it gets version 1, so existing scripts need no change. What an API Key can use changes in a way that breaks scripts only in a new version. The old one is then deprecated, but keeps working until a release with a new first number.

### Security

- Sign-in attempts are limited. After 10 wrong passwords for one username from one address, or 50 from that address over all usernames, Board Keeper checks no more passwords from there for 15 minutes. Passkeys keep working. If you run Board Keeper behind a reverse proxy, check that it sends `X-Forwarded-For`: without it, all visitors count as one address. The same happens if the proxy isn't on the same machine or a private network, unless you add its address as [the self-hosting guide](https://github.com/oliverJuhasz/board-keeper/blob/1.6.0/docs/self-hosting.md#a-proxy-that-isnt-on-a-private-network) now describes.

## [1.5.0] - 2026-12-26

### Added

- Pages to read the Rulebooks on, for everyone with an Account. A Game that has Rulebooks leads to them from its menu on the start page and from its own page. A search goes through all of the Game's Rulebooks and shows the passages that match best, each with its page and a link to where it stands. A Rulebook opens as a text to read, with its contents always within reach.
- Icons for the Games, on the start page and on each Game's page. Whoever runs Board Keeper puts them, as `icon.png`, in the same folders as the Rulebooks; it comes with none. A Game without one shows a tile with the first letter of its name. [The self-hosting guide](https://github.com/oliverJuhasz/board-keeper/blob/1.5.0/docs/self-hosting.md#icons-for-the-games) says how to add them.
- The MCP server's `list_rulebooks` lists the Rulebooks of every Game when an AI agent names no Game, and the API does at `/api/rulebooks`.

### Changed

- A page opens at its top, and going back returns to where you had scrolled to. Until now, a page could open as far down as the one before it was scrolled.

## [1.4.0] - 2026-12-22

### Added

- A Game Module for Slay the Spire: a Cooperative Game without points, whose Plays are recorded with only whether the group won, for one to four Players, each with a character as their Player Setup. The Act the Play ended in and the Ascension level are Variants.
- A Game Module for Through the Ages: A New Story of Civilization, with New Leaders and Wonders, for two to four Players. A Play is won on culture points, or because everyone else resigned. The full game and the Handbook's two shorter ways to play, the shorter game and the first game, are a Variant. The first edition, A Story of Civilization, is not supported.
- Rulebooks: whoever runs Board Keeper can put the rules of its Games, as Markdown files, in a folder that the container reads when it starts. AI agents look rules up in them with three new tools of the MCP server, which list a Game's Rulebooks, search them, and read a section or all of one. The MCP server tells agents to quote the Rulebook and page instead of answering from memory. Only Games with a Game Module of their own can have Rulebooks, and Board Keeper comes with none. [The self-hosting guide](https://github.com/oliverJuhasz/board-keeper/blob/1.4.0/docs/self-hosting.md#rulebooks) says how to add them.

### Fixed

- The MCP server tells AI agents the right place to look for the names of Score Categories, Variants, Expansions and the rest of a Game Module's keys: `names` in each answer. It used to say `texts`.

## [1.3.0] - 2026-12-14

### Added

- A Game Module for Caverna: Cave vs Cave, with Era II: The Iron Age and its Quick Start and Short Game variants, for one or two Players; played alone, it is recorded for score only. Scores are whole numbers, so Era II's half points for iron and gold are rounded down, and a tie that this makes is left to the recorder.

## [1.2.1] - 2026-12-08

### Changed

- The Player Setup choices that are lists of names are offered in alphabetical order, in the language Board Keeper is shown in, so they are easier to find: Santorini's God Powers and Heroes, the Wonder boards of 7 Wonders, the Lords of Waterdeep, the Spirits of Spirit Island and the heroes of Last Bastion.
- In a Play won outright, such as by a supremacy in 7 Wonders Duel, ticking a Player as winner unticks the one ticked before.

### Fixed

- A Play of Santorini has only one winner: ticking a Player as winner unticks the one ticked before, and a Play with two winners is refused.

## [1.2.0] - 2026-12-07

### Added

- A Game Module for Santorini, with Golden Fleece: a Game without points, whose Plays are recorded with only the winner, for two or three Players, each with a God Power or a Hero as their Player Setup. The 4-player team game is not supported.

## [1.1.0] - 2026-12-02

### Added

- An MCP server at `/mcp`, through which AI agents use Board Keeper with an API Key, whether they run in an assistant's cloud or on someone's own computer. They can find out who they act as, and read the Games with their Score Pads, the Players, the play history and the statistics. As far as the Account may, they can also record Plays, after a preview that asks the person about a tie the scores can't decide, change, delete and recalculate them, and add, change and remove Games and Players. Names come in the language of the API Key's Account. The settings page shows the MCP server's address under API keys, and the self-hosting guide says what an installation needs for agents.
- Showing Board Keeper light or dark, or the same as the device, which is where it starts. It is chosen in Settings, for each device on its own.

### Changed

- The start page offers each Game only once to play again, with its most recent Play, instead of once for every group of Players it was played with. It finds them among the last 50 Plays instead of the last 10, so a Game played many times in a row still leaves room for others.

### Fixed

- The offers to play again on the start page are named as they read on screen, so voice control finds them by what they show, and screen readers now also say the day each was played.

## [1.0.0] - 2026-11-27

### Added

- Accounts that sign in with a password or a Passkey. The first Admin is created through a one-time Setup Link, everyone else through an Invite. A forgotten password is solved with a Reset Link.
- Players, who exist with or without an Account.
- Roles made of fine-grained Permissions, with pages for managing Roles and Accounts.
- A catalogue of Games, each with how its Plays are recorded by default.
- Recording Plays of any Game in the catalogue: competitive or Cooperative, in points or with only the winner, with Placings and shared wins.
- Putting the Players of a Play in another order while it is recorded or edited, by dragging or from the keyboard. The Score Pad's columns follow that order, and the Play keeps it.
- Game Modules, which bring a Game with a Score Pad of its own, its Expansions, Variants, Player Setup, Tie-breakers, Victory Types and way of playing alone: 7 Wonders (with Leaders and Cities), 7 Wonders Duel (with Pantheon and Agora), Calico, Hadara, Harmonies, Last Bastion, Lords of Waterdeep (with Scoundrels of Skullport), Spirit Island and Wyrmspan.
- A start page that gets to recording a Play in one or two taps: recent Plays to play again, and the most recently played Games first.
- The play history, filterable by "my plays", Game, Player and date, with editing and deleting Plays according to Permissions.
- Recalculation of a Play, or of every Play of a Game by an Admin.
- Statistics per Game and per Player: wins and win rates, best and average scores, average Placings, and averages per Score Category.
- Installing Board Keeper as an app on a phone's home screen, with a notice when a new version is ready.
- Recording Plays without a connection: they wait on the device and are sent once Board Keeper can be reached.
- API Keys, with which scripts and AI agents use Board Keeper as an Account, and the API described in Swagger UI.
- Exports of every Game, Player and Play as one file, for Admins, from "Export and import" in the account menu: to use elsewhere, or to import into another Installation. An Export holds nothing about Accounts, so it is no backup of the Installation.
- Imports of an Export into another Installation, from the same page. A review first says what it would add and which Plays this Installation can't take, and asks who each of its Players is here. Plays keep their Results and who recorded them, and a Play that is already there is left as it is.
- The interface in English, Dutch and Hungarian.
- An About page, opened from the account menu: the running version, where its source code is, and the licence.
- A container image, an example Docker Compose file and a self-hosting guide. Images are tagged with their version, `latest` for the newest release, `snapshot` for the newest change, and `sha-…` for each change.

[unreleased]: https://github.com/oliverJuhasz/board-keeper/compare/1.6.0...HEAD
[1.6.0]: https://github.com/oliverJuhasz/board-keeper/compare/1.5.0...1.6.0
[1.5.0]: https://github.com/oliverJuhasz/board-keeper/compare/1.4.0...1.5.0
[1.4.0]: https://github.com/oliverJuhasz/board-keeper/compare/1.3.0...1.4.0
[1.3.0]: https://github.com/oliverJuhasz/board-keeper/compare/1.2.1...1.3.0
[1.2.1]: https://github.com/oliverJuhasz/board-keeper/compare/1.2.0...1.2.1
[1.2.0]: https://github.com/oliverJuhasz/board-keeper/compare/1.1.0...1.2.0
[1.1.0]: https://github.com/oliverJuhasz/board-keeper/compare/1.0.0...1.1.0
[1.0.0]: https://github.com/oliverJuhasz/board-keeper/releases/tag/1.0.0
