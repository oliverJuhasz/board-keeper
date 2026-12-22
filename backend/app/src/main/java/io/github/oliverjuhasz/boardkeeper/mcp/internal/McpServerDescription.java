package io.github.oliverjuhasz.boardkeeper.mcp.internal;

import io.github.oliverjuhasz.boardkeeper.about.RunningVersion;
import io.modelcontextprotocol.server.McpServer.StatelessSyncSpecification;
import org.springframework.ai.mcp.customizer.McpStatelessSyncServerCustomizer;
import org.springframework.stereotype.Component;

/**
 * What the MCP server tells an agent about itself when the agent connects: its name, its version,
 * and instructions that the agent's app hands to the model. Like the tools' descriptions, the
 * instructions are read by a model rather than a person, so they are in English only.
 */
@Component
class McpServerDescription implements McpStatelessSyncServerCustomizer {

    static final String INSTRUCTIONS = """
            Board Keeper records the board games a group of people play and how each one ended, and \
            keeps their statistics. You act as the Account whose API Key you were given, with what that \
            Account may do.

            - Start with who_am_i: it names the Account's Player, who is "I" and "me" when the person \
            you help speaks of themselves.
            - Tools refer to Games, Players and Plays by id. Find the ids with the tools that list them.
            - A Play is one occasion on which some Players played a Game to the end. A Game is scored by \
            its Game Module, which names its Score Categories, Variants, Expansions, Victory Types and \
            Player Setup with keys. Where an answer holds such keys, it brings their names in "names", \
            under "<module key>.name", "<module key>.category.<key>", "<module key>.variant.<key>" and so on.
            - Names come in the Account's language. Speak with the person in theirs.
            - Never answer a question about a Game's rules from memory: editions differ, and exceptions are \
            easily forgotten. Look it up in the Game's Rulebooks, with list_rulebooks, search_rulebooks and \
            read_rulebook. For more than one question about a Game, read the Rulebooks in play whole, once.
            - Ask which Expansions are in play if it can matter: a rule of one that isn't doesn't count. The \
            complete rules win over a Rulebook that teaches a first game, and what the group decided itself, \
            in a Rulebook such as "Rulings", wins over both.
            - Answer about the rules in a sentence or two, then quote the passage, with its Rulebook and page. \
            Where the Rulebooks don't settle it, say so, and say what is your own reading. The text of a card \
            is often not in them: ask the person to read it to you. If the Game has no Rulebooks here, say \
            that before you answer from anywhere else.
            - A refused call answers with a "code", such as "players.notFound", and the same "status" as \
            Board Keeper's API would. Put the call right if you can; otherwise tell the person why.
            """;

    private final RunningVersion version;

    McpServerDescription(RunningVersion version) {
        this.version = version;
    }

    @Override
    public void customize(StatelessSyncSpecification server) {
        String release = version.release() != null ? version.release() : "snapshot";
        server.serverInfo("Board Keeper", release).instructions(INSTRUCTIONS);
    }
}
