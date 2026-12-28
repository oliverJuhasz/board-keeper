---
status: accepted
---

# Programs name the API's version in a header

A program that uses the API names the version it was written for in the `API-Version` header, such as `API-Version: 1`. Without the header it gets version 1, so every program written before there were versions keeps working. A change that breaks programs gets a new version, a whole number, at the addresses it changes, and the version before it stays available beside it. From that moment the older version is deprecated: it still works, but its answers, the API's description and the changelog all say that it will go. An address that didn't change answers to the new version too. Spring MVC's own API versioning picks the controller method.

The promise covers what an API Key can use, because that is what programs use (ADR 0017). Signing in, Admin work and the rest of what only the frontend calls may change in any release, since the frontend is released along with the backend. The MCP server is not versioned: an agent reads the list of tools anew each time it connects.

## Considered options

- **The version in the address**, as `/api/v1/…`. Easier to see and to try in a browser, and each version has addresses of its own in Swagger UI. But every address would have moved, and the old ones would have had to be kept for existing programs and for apps that had not been reloaded yet.
- **Only a written promise**, with a new first number for every release that breaks programs. No code, but a program and the Installation would have to be updated at the same moment.

## Consequences

- Adding an address, an optional field to a request or a field to an answer is not a breaking change, so programs must ignore fields they don't know. Neither is a new Game Module, or a new key, code or Permission. Removing or renaming something, changing what it means, or requiring what was optional is breaking.
- Taking a deprecated version away breaks the programs that still name it, so it needs a release with a new first number. A program without the header must not quietly move on to the next version, so taking away version 1 also means deciding what such a program gets.
- OpenAPI describes each address and method once, so two versions of one can't be told apart well in a single description. That is settled when version 2 comes.
