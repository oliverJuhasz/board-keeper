---
status: accepted
---

# AI agents use an MCP server built into Board Keeper

Board Keeper serves an MCP server at `/mcp`, so that AI agents can use it through tools, whether they run in an assistant's cloud or on someone's own computer. It is part of the application, built with Spring AI's MCP server starter. Each tool sits beside the controller of the action it offers and calls it, so it has the same checks and the same Problems as the API. It is stateless: every request stands alone, and where the form would ask the recorder who won a tie, the tool names the tied Players and the agent asks. An agent signs in with an API Key, sent as a Bearer token, and acts as its Account with the limits of ADR 0017. A signed-in browser session is not accepted there. A valid API Key keeps working at `/mcp` whatever else an Installation switches on, so a gateway or proxy in front of Board Keeper that sends one is never pulled into another sign-in.

## Considered options

- **A separate program on the agent's computer** that turns tool calls into API calls. It needs no change to the backend, but it has to be shipped and installed on its own, it depends on an API that isn't versioned yet, and it can't serve assistants that connect from their cloud.
- **A separate container beside the application.** One more image to build, and one more container for every Installation to run.
- **`/api/mcp`**, under the rules that already guard the API. Rejected because MCP is a protocol of its own, not part of the REST API, and `/mcp` is the address clients and guides expect.
- **OAuth from the start.** The MCP specification describes it, and some assistants, such as ChatGPT's connectors, accept nothing else. It makes Board Keeper an authorization server, and an Installation whose gateway already handles signing in must keep working, so it comes later as something each Installation switches on, off by default. Its own ADR will supersede ADR 0017.
- **Elicitation**, in which the server asks the person directly in the middle of a tool call, for ties. Not every client supports it, and it needs a session for each agent.

## Consequences

- `/mcp` is outside `/api`, so it has security rules of its own, and the frontend can never have a page at that address.
- Every action of the API on Games, Players, Plays and statistics that is open to non-Admins also has a tool.
- Tools answer in the Account's language. Their descriptions are read by a model, not a person, so they are written in English in the code only.
- Board Keeper finds and calls the tools itself rather than through Spring AI's scanner, which reports a refusal only as an exception's message and sends an answer either as JSON or as text. Board Keeper's tools refuse with the API's status and code, and answer in both forms.
