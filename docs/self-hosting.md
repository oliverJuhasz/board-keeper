# Running Board Keeper yourself

Board Keeper runs as two containers: the application, which serves both the API and the web app, and a PostgreSQL database. This guide sets them up with Docker Compose, and covers the first Admin, updates, backups, moving Plays to another installation, and getting back in when the only Admin has forgotten their password.

How your installation is reached from outside (your network, a reverse proxy, a certificate), when it is updated and when it is backed up are yours to decide. This guide says what Board Keeper needs from them, not how to set them up.

## What you need

- A machine that runs Docker with Docker Compose (the `docker compose` command). Board Keeper and PostgreSQL together use about 400 MB of memory when idle; leave them 1 GB. The machine's processor can be Intel or AMD (`amd64`), or 64-bit ARM (`arm64`), such as a Raspberry Pi 4 or 5 with a 64-bit system; Docker picks the right image by itself. Releases up to 1.5.0 are for Intel and AMD only.
- An address that people reach Board Keeper at over **https**, such as `https://boardkeeper.example.com`. Board Keeper works over plain http too, but browsers allow passkeys and installing it as an app only over https (or on `localhost`), and the sign-in cookie is marked secure only then.

## Starting it

1. Make a folder for it, and put two files from this repository's `deploy/` folder in it: `compose.yaml` and `.env.example`.
2. Rename `.env.example` to `.env` and fill it in:
   - `POSTGRES_PASSWORD`: a long random password for the database, for example the output of `openssl rand -base64 32`. You never type it anywhere else.
   - `BOARDKEEPER_URL`: the https address people open, without a path. Leave it out and Board Keeper works without passkeys.
   - `BOARD_KEEPER_PORT`: the port on this machine that Board Keeper answers on, 8080 unless you change it.
3. Start it:

   ```bash
   docker compose up -d
   ```

4. Board Keeper has no Accounts yet, so it writes a one-time link for creating the first Admin to its log:

   ```bash
   docker compose logs app
   ```

   Look for a line like `/setup?token=…`, add it to your address (`https://boardkeeper.example.com/setup?token=…`) and open it. Choose the first Admin's username, password and name there. The link works once; a new one is written each time Board Keeper starts, until the first Admin exists.

5. Invite the others from the **Players** page: add a Player for each person, then "Invite" gives a link to send them. Board Keeper sends no email.

## Behind a reverse proxy

Board Keeper expects a reverse proxy in front of it to handle https: the proxy holds the certificate and passes the requests on to Board Keeper's port. Any proxy will do (Caddy, nginx, Traefik, or the one built into a NAS). Board Keeper needs this from it:

- Pass every path through, unchanged. The web app, the API (`/api/…`), the MCP server for AI agents (`/mcp`) and the health check (`/actuator/health`) all live at the same address.
- Send the `X-Forwarded-Proto` header (and preferably `X-Forwarded-Host`), so Board Keeper knows the visitor came in over https. Most proxies do this by default.
- Send the `X-Forwarded-For` header, with the visitor's address, for the [limits on sign-in attempts](#limits-on-sign-in-attempts). Most proxies do this by default too.
- Pass the `Authorization` header through, for programs that use an API Key. Most proxies do this by default.
- Allow requests as large as an Export, to import one. A few thousand Plays make a file of a few megabytes; nginx, for one, allows 1 MB unless `client_max_body_size` says otherwise.
- Nothing else is needed: no WebSockets, no sticky sessions.

Set `BOARDKEEPER_URL` to the address the proxy answers at, exactly as people type it, and start Board Keeper again with `docker compose up -d`.

### A proxy that isn't on a private network

Board Keeper believes the `X-Forwarded-…` headers only from a proxy on the same machine or a private network (addresses such as 10.x, 172.16–31.x and 192.168.x). From anywhere else it ignores them: the sign-in cookie then isn't marked secure, and all visitors count as one address for the limits on sign-in attempts.

If your proxy reaches Board Keeper from another address, such as a server elsewhere on the internet, add that address to the `app` service's `environment` in `compose.yaml`, and start Board Keeper again with `docker compose up -d`:

```yaml
      SERVER_TOMCAT_REMOTEIP_INTERNALPROXIES: 203.0.113.7/32
```

Write it as a range, with `/32` after a single IPv4 address. It replaces the private networks, so list any of those you still need too, separated by commas: `203.0.113.7/32,192.168.0.0/16`. List only addresses of your own proxies, because Board Keeper believes whatever they say about the visitor.

### Limits on sign-in attempts

After 10 wrong passwords for one username from one address, or 50 from that address over all usernames, Board Keeper checks no more passwords from there for 15 minutes. Other addresses, passkeys and people who are already signed in aren't affected. The log then has a line that starts with "Too many sign-in attempts from" and names the address. Restarting Board Keeper ends the wait.

Board Keeper takes the visitor's address from `X-Forwarded-For`. If your proxy doesn't send it, every visitor seems to come from the proxy, and one person's wrong passwords can keep everyone waiting. Let visitors from outside reach Board Keeper only through the proxy, not its port directly: someone who reaches the port can make up that header, and so an address.

## Updating

Board Keeper is published as container images. `BOARD_KEEPER_IMAGE` in `.env` says which one runs; left out, it is `latest`, the newest release. To update to it:

```bash
docker compose pull
docker compose up -d
```

Board Keeper updates its database by itself when it starts. Sessions survive, so nobody is signed out. Phones and browsers that have Board Keeper open show "A new version of Board Keeper is ready" with a Reload button.

Every image has a tag, the part after the colon in `ghcr.io/oliverjuhasz/board-keeper:latest`:

| Tag | What it is |
|---|---|
| `latest` | The newest release. |
| `1.2.3` | One release. It never changes. |
| `snapshot` | The newest change, released or not. It is usually ahead of `latest`, and less tried. |
| `sha-1a2b3c4` | One change, named after its commit. It never changes. |

To run something other than the newest release, set `BOARD_KEEPER_IMAGE` in `.env`, for example to `ghcr.io/oliverjuhasz/board-keeper:1.2.3`, and run the two commands above.

**About Board Keeper**, in the account menu, shows what is running. A release shows its number. Anything else shows as a Snapshot, with its `sha-…` tag and how many changes it is past the newest release.

What changed in each release is in [`CHANGELOG.md`](../CHANGELOG.md). When the first number of a version goes up, as from 1.4.0 to 2.0.0, updating needs something from you, such as a setting that was renamed: read the changelog first.

Going back to an older version than the one that last ran is possible only from a backup made with that older version: database updates only go forward.

## Backups

All of Board Keeper's data lives in the database, in the volume `db-data` (to Docker, `board-keeper_db-data`). The application keeps nothing on disk. If you added [Rulebooks](#rulebooks) or Icons, they are not in the database: keep a copy of their folder yourself.

To make a backup while Board Keeper runs:

```bash
docker compose exec -T db pg_dump --username boardkeeper --format custom boardkeeper > board-keeper.dump
```

Keep the file somewhere other than the machine Board Keeper runs on. How often to make one, and where to keep them, is up to you; a backup made by a scheduled job, such as one run by cron, is the one you'll have when you need it.

To restore a backup, stop the application, load the backup into the database, and start the application again:

```bash
docker compose stop app
```

```bash
docker compose exec -T db pg_restore --username boardkeeper --dbname boardkeeper --clean --if-exists < board-keeper.dump
```

```bash
docker compose start app
```

`--clean` replaces what the database holds with the backup's contents. Everything recorded since the backup is gone.

An Admin can also save an Export, from **Export and import** in the account menu: one file with every Game, Player and Play, but nothing about Accounts. It is no backup of the installation. Still, should the database be lost without a backup, importing an Export into a new Board Keeper brings back the Plays; only the Accounts have to be set up again, by inviting everyone to claim their Player. An Export can't be made by a scheduled job, so keep making backups.

## Moving Plays to another installation

The Plays of one Board Keeper can be brought into another, such as when two groups of players join up:

1. In the first, an Admin opens **Export and import** from the account menu and downloads an Export.
2. Make a backup of the other one: an Import can't be undone.
3. In the other, an Admin chooses that file under **Import**. Board Keeper first says what it would add, and which Plays it can't take, such as those of a Game that only a newer Board Keeper can score. It asks who each Player of the Export is there, and suggests who they most likely are: the same Player as in a Play it has already, or else a Player of the same name. Anyone else can become a new Player.
4. **Import** adds the Plays as they were: with their Results, and with who recorded them and when.

Importing the same Export again adds nothing, and a Play that is already there is left as it is. The two needn't run the same version, but an Export made by a newer Board Keeper may need the other one to be updated first; it says so.

## When the only Admin has forgotten their password

Any Admin can create a Reset Link for someone else's Account, from that Player's menu on the Players page. When no Admin can sign in, run this on the machine, with the Admin's username:

```bash
docker compose exec app java -jar board-keeper.jar --reset-link-for=USERNAME
```

It prints a one-time link such as `/reset-password/…`. Add it to your address and open it to choose a new password. It works for 24 hours. Board Keeper keeps running meanwhile.

## Letting programs use Board Keeper

A script or an AI agent can use Board Keeper with an API Key, which someone creates on their settings page. It acts as their Account, but never does Admin work. Admins may use API Keys from the start; to let others, give the permission "Use API keys" to one of their Roles. Taking it away stops their API Keys at once, and disabling an Account deletes them. The API is described at `/swagger-ui.html` on your installation.

A script should name the version of the API it was written for in a header, `API-Version: 1`, and ignore fields it doesn't know. When something an API Key can use changes in a way that would break scripts, it gets a new version. The old one is then deprecated: it keeps working, and its answers carry a `Deprecation` header, until a release with a new first number, such as 2.0.0, takes it away. Without the header, a script gets version 1.

### AI agents

AI agents, such as Claude, use Board Keeper through its MCP server at `/mcp` on your installation, with an API Key like any other program: they can record Plays, look up the play history and statistics, and keep the Games and Players, as far as the Account may. They can also look a rule up, if you add [Rulebooks](#rulebooks). Each person finds the address, and how to send their API Key, under "Use with an AI agent" on their settings page.

- **An agent on someone's own computer**, such as Claude Code or Claude Desktop with a server of its own, reaches Board Keeper the way their browser does.
- **An assistant that connects from its own cloud**, such as a custom connector on claude.ai, needs your installation to be reachable from the internet, over https on port 443. It also has to send the API Key in the `Authorization` header: claude.ai's custom connectors can, under "Request headers", which not every account has yet.
- **Assistants that accept nothing but OAuth**, such as ChatGPT's connectors, can't use Board Keeper yet.

The MCP server asks nothing more of your proxy than the rest of Board Keeper does: it answers each request with plain JSON, and keeps no stream open.

## Rulebooks

People forget rules, and an AI agent that answers from memory gets them wrong. Give Board Keeper the Rulebooks of your Games, and you can read and search them while you play: a Game that has any leads to them from its "…" menu on the start page and from its own page. An agent can look a rule up too, and quote it with its page. Board Keeper comes with none, because rulebooks belong to their publishers. Which ones you add, and who can reach your installation, is your responsibility: everyone with an Account, and every agent with an API Key, can read them.

A Rulebook is a text file in Markdown, saved as UTF-8. Its headings (`#`, `##` and so on) divide it into sections: they are its contents, and what a search finds, so a Rulebook without headings is hard to use. A link such as `[Setup](#setup)` leads to the section with that heading, as on GitHub. Where a printed page starts, put `<a id="page-12"></a>` on a line of its own, and Board Keeper and agents can name the page. Tables work, and `<br>` starts a new line. Any other HTML is shown as it is written, and pictures are not shown, only their descriptions.

1. Make a folder `content` beside `compose.yaml`, and in it a folder for each Game, named after the key of its Game Module:

   ```
   content/
     seven-wonders/
       icon.png
       Rulebook.md
       Leaders.md
     through-the-ages-new-story/
       Code of Laws.md
       Handbook (first game).md
       Rulings.md
   ```

   The keys are the names of the folders in [`backend/games`](../backend/games), without `generic`: only the Games that come with Board Keeper can have Rulebooks and Icons.

2. Name each file the way you want the Rulebook to be called: `Leaders.md` becomes "Leaders". People and agents choose by that name, so let it say which Expansion a Rulebook is for, and which one only teaches a first game. What your group decided itself can go in a file such as `Rulings.md`, which agents are told to put above the others.
3. In `compose.yaml`, take the `#` off the two lines about `./content` under `app`. The container can only read the folder.
4. Start Board Keeper again, now and whenever you change something in the folder, because it reads the folder only when it starts:

   ```bash
   docker compose up -d --force-recreate app
   ```

5. Check its log, which says how many Rulebooks and Icons it read, and warns about every folder or file it left out:

   ```bash
   docker compose logs app | grep /content
   ```

The Rulebooks and Icons are in no backup of the database and in no Export.

### Icons for the Games

A Game can have an Icon, which stands beside its name on the start page and on its own page. A Game without one shows the first letter of its name. As with Rulebooks, only the Games that come with Board Keeper can have one.

Put the picture in the Game's folder, beside its Rulebooks if it has any, and start Board Keeper again. If you have no such folder yet, follow the steps [above](#rulebooks): they are the same for Icons. The picture:

- has to be named `icon.png`, and be a PNG. A picture of another kind doesn't become one by giving it that name: save it as a PNG in a picture editor.
- has to be at most 1 MB.
- is best square, about 256 by 256 pixels. Of any other shape, only the middle is shown.

A picture that can't be used is left out, with a warning in the log that says why. To change an Icon, replace the file and start Board Keeper again; the new picture then shows the next time someone opens the start page.

Board Keeper comes with no Icons, because the Games' pictures belong to their publishers, as the Rulebooks do.

## Checking that it runs

`https://boardkeeper.example.com/actuator/health` answers with `"status":"UP"` while Board Keeper and its database are fine. A monitoring tool can watch that address.

The logs show what happened, newest last:

```bash
docker compose logs --tail 100 app
```

## If you change Board Keeper's code

Board Keeper is licensed under the GNU Affero General Public License, version 3 or later. If you modify it and let others use your modified version over a network, the licence requires you to offer them its source code (section 13). The About page, opened from the account menu, links to Board Keeper's own repository; point its links at yours with these environment variables of the `app` container:

| Variable | What it is |
|---|---|
| `BOARDKEEPER_SOURCE_REPOSITORY` | Your repository's page, such as `https://example.org/you/board-keeper`. The page shows the address itself. |
| `BOARDKEEPER_SOURCE_URL` | The code of the version that runs, where `{commit}` stands for the commit your build was made from, such as `https://example.org/you/board-keeper/tree/{commit}`. |
| `BOARDKEEPER_SOURCE_RELEASES` | What is new in a release, where `{version}` stands for the release, such as `https://example.org/you/board-keeper/releases/{version}`. |

Set the first or the last to nothing (`BOARDKEEPER_SOURCE_REPOSITORY=`) and the page leaves that link out.

Your copy calls itself a version, such as 1.2.3, only when it is built from a commit that has that git tag. Any other build is a Snapshot.

## Settings

| In `.env` | What it is |
|---|---|
| `POSTGRES_PASSWORD` | The database's password. Required. |
| `BOARDKEEPER_URL` | The https address people open. Passkeys need it. |
| `BOARD_KEEPER_PORT` | The port on the machine that Board Keeper answers on. 8080 if left out. |
| `BOARD_KEEPER_IMAGE` | The image to run. The newest release (`ghcr.io/oliverjuhasz/board-keeper:latest`) if left out. "Updating" lists the other tags. |

## When something is wrong

- **The sign-in page offers no passkeys.** `BOARDKEEPER_URL` isn't set, or Board Keeper wasn't started again after setting it. If the application doesn't start at all and its log names `BOARDKEEPER_URL`, the address isn't an https one.
- **Passkeys fail.** The address in the browser must be exactly the one in `BOARDKEEPER_URL`.
- **Everyone is told there were too many wrong passwords.** The proxy isn't sending `X-Forwarded-For`, or Board Keeper doesn't believe it because the proxy [isn't on a private network](#a-proxy-that-isnt-on-a-private-network), so all visitors count as one address. The address in the log's "Too many sign-in attempts from" line is then the proxy's.
- **The app can't be installed on a phone.** Phones offer it only over https.
- **The session cookie isn't marked secure, although the address is https.** The proxy isn't sending `X-Forwarded-Proto`, or Board Keeper doesn't believe it because the proxy [isn't on a private network](#a-proxy-that-isnt-on-a-private-network).
- **Board Keeper doesn't start, and the log mentions the database.** Check that the `db` container runs (`docker compose ps`) and that `POSTGRES_PASSWORD` hasn't changed since the database was first created: PostgreSQL keeps the password it was created with.
- **A Rulebook or an Icon is missing.** The log says why: `docker compose logs app | grep "left out"`. A folder's name must be exactly the key of a Game Module, a Rulebook must end in `.md` and be saved as UTF-8, an Icon must be a PNG picture named `icon.png`, and the user the container runs as (number 10001) must be allowed to read both: `chmod -R a+rX content` allows everyone on the machine to.
