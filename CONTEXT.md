# Board Keeper

Board Keeper records the board games a group of people play and how each one ended, so they can look back at their history and statistics.

## Language

### Games and plays

**Game**:
A board game as a product, such as Wingspan or Catan. Each Game is scored by one Game Module.
_Avoid_: Title, board game. Don't use "game" for one occasion of playing; that is a Play.

**Expansion**:
An add-on product for a Game, such as Oceania for Wingspan, or a part of one that is played with on its own, such as Undermountain, one of the two halves of Scoundrels of Skullport for Lords of Waterdeep. It can change how the Game is played and scored, for example its player count, its Score Categories or what can be chosen in a Player Setup.
_Avoid_: Add-on, extension, DLC

**Variant**:
A setup option of a Game, chosen for each Play, that can change how it is scored. It is a choice between options (Harmonies' board side A or B), an on/off switch (Calico's family variant), or a number in a range (the adversary level in Spirit Island).
_Avoid_: Mode, house rule, option

**Setup**:
The Expansions and Variants chosen for a Play as a whole. Choices for individual Players are their Player Setup.
_Avoid_: Configuration

**Player Setup**:
The choices made for one Player in a Play, such as their Spirit and its aspect in Spirit Island, or their Wonder and its side in 7 Wonders. The Game Module declares which choices exist, and may allow a Player more than one, such as two Spirits in a Solo Play.
_Avoid_: Character, faction, identity

**Play**:
One occasion on which a group of Players played a Game to the end, with a particular Setup. A game that was abandoned part-way is not a Play.
_Avoid_: Session, match, game, game night

**Cooperative**:
Describes a Play in which all Players win or lose together against the game. The opposite is competitive.
_Avoid_: Team game

**Recording Mode**:
How much of a Play's outcome is recorded. **Points** records scores: one per Player, or one group score in a Cooperative Play. **Winner only** records just who won. A Game Module sets the default, and the recorder can switch it for each Play.
_Avoid_: Scoring type, outcome type

**Solo Play**:
A Play with a single Player. Whether a Game supports it, and how it is recorded (against an automated opponent, against a target, or for score only), is up to its Game Module. A Solo Play has no Placing. Played for score only, it is neither won nor lost; played against an automated opponent, it is won or lost.
_Avoid_: Single-player game

**Victory Type**:
How a Play was won, for Games that can be won in more than one way, such as on points or by scientific supremacy in 7 Wonders Duel.
_Avoid_: Win condition, ending

**Rulebook**:
The rules of a Game or of one of its Expansions, as text to read in Board Keeper. A Game can have several. Whoever runs the Installation adds them: Board Keeper comes with none.
_Avoid_: Manual, rules, instructions

**Icon**:
A small picture that stands for a Game beside its name. Whoever runs the Installation adds it.
_Avoid_: Logo, cover, thumbnail

### Scoring

**Game Module**:
The package that adds support for one Game to Board Keeper: how its Plays are recorded and scored.
_Avoid_: Plugin, extension, score sheet

**Generic Module**:
The built-in Game Module for any Game that has no module of its own, which is every Game someone adds to the catalogue by hand. It records only totals, or only the winner.
_Avoid_: Default game, fallback

**Score Pad**:
What is filled in for each Player at the end of a Play of a Game: one row per Score Category, as on the paper pad in the box. Which rows it has can depend on the Setup, and on whether it is a Solo Play.
_Avoid_: Score sheet, scorecard

**Score Category**:
One named value recorded or calculated for each Player in a Play, such as "Eggs" in Wingspan; a row of the Score Pad.
_Avoid_: Score line, field

**Tie-breaker**:
How Players with equal totals are put in order. It is a Score Category, whether or not it counts toward the total (civilian points in 7 Wonders Duel count, leftover food in Wingspan doesn't). Where a Game decides a tie for first place by something that is not recorded, such as the number of cat tokens in Calico, the recorder is asked who won it. Players still tied share a Placing.
_Avoid_: Tiebreak rule

**Result**:
What one Player got in one Play: their Score Categories, total and Placing, or simply whether they won.
_Avoid_: Score, outcome

**Placing**:
A Player's position at the end of a competitive Play. Tied Players share a Placing, and everyone in first Placing has won.
_Avoid_: Rank, position

**Head-to-head Record**:
How one Player did against another in the competitive Plays both took part in, whoever else played: how often they finished ahead, behind or tied. The better Placing is ahead. In a Play recorded with only the winner, the winner is ahead of the others, and of two Players who both didn't win it, it isn't known who was.
_Avoid_: Rivalry, matchup, duel

**Recalculation**:
Running a Game Module's scoring again over the values recorded for past Plays, replacing their stored Results. It happens only on request.
_Avoid_: Rescoring

### People

**Player**:
A person who takes part in plays. A Player exists whether or not anyone has registered for them, so people without an Account still appear in results.
_Avoid_: User, participant, member

**Account**:
A registered login to Board Keeper, belonging to one real person. Every Account claims exactly one Player.
_Avoid_: User, profile, login

**Claim**:
The link from an Account to the Player who is its owner. Once claimed, that Player's history is the Account owner's history.
_Avoid_: Link, bind

**Setup Link**:
The one-time link, written to the server's log while no Account exists, that creates the first Admin.
_Avoid_: Install link, bootstrap token

**Invite**:
An offer from an Admin to the person behind a Player to register an Account that claims that Player: a link that works once and for a limited time. Registering is only possible through an Invite.
_Avoid_: Invitation code, sign-up link

**Reset Link**:
A one-time link that lets the owner of an Account choose a new password, created for them by an Admin. Board Keeper sends no email, so this is how a forgotten password is solved. When the only Admin has forgotten theirs, a command run on Board Keeper's container creates one.
_Avoid_: Recovery link, forgot-password link

**Passkey**:
A way to sign in to an Account with a phone, computer or security key, by fingerprint, face or PIN, instead of typing the password. An Account can have several, and keeps its password as well.
_Avoid_: Security key (one kind of device that holds passkeys), WebAuthn credential

**API Key**:
A secret an Account creates so that a program, such as a script or an AI agent, can use Board Keeper as that Account without signing in. It can't do Admin work or change how its Account signs in.
_Avoid_: Token, access token, personal access token, app password. Don't shorten it to "key": a Game Module has a key of its own.

**Disabled Account**:
An Account that can no longer sign in. Its Player and its history stay, and it can be enabled again.
_Avoid_: Deleted account, banned, locked

### Access

**Permission**:
One thing an Account may do, such as "delete any Play".
_Avoid_: Grant, right, authority

**Role**:
A named set of Permissions given to Accounts. An Account can hold several Roles and may do anything any of them allows.
_Avoid_: Permission set, group

**Admin**:
The built-in Role that holds every Permission; also any Account holding it. Only an Admin can manage Roles, Accounts and Invites. At least one Account always holds the Role.

**Member**:
The built-in Role an Invite gives unless the Admin picks another.

### Between installations

**Installation**:
One running Board Keeper, with its own database, Accounts, Players and Plays.
_Avoid_: Instance, server, deployment

**Export**:
A file holding an Installation's Games, Players and Plays, to use them elsewhere or for an Import. It holds nothing about Accounts, so it is no backup of the Installation, though an Import of it brings back the Plays if the database is lost.
_Avoid_: Backup (a copy of the whole database), dump, archive

**Import**:
Adding the Plays of an Export to an Installation, together with the Players and Games they need. Plays already there are left as they are.
_Avoid_: Restore, sync, merge. "Merge" is kept for merging duplicate Players.

## The main terms in the interface's other languages

| English | Dutch | Hungarian |
|---|---|---|
| Game | spel | játék |
| Play | partij | parti |
| Player | speler | játékos |
| Rulebook | spelregelboek | szabálykönyv |
| Icon | icoon | ikon |
| Passkey | passkey | passkey |
| API Key | API-sleutel | API-kulcs |

The interface addresses people informally in both: "je" in Dutch, tegezés in Hungarian.
