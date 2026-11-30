package io.github.oliverjuhasz.boardkeeper.players.internal;

import io.github.oliverjuhasz.boardkeeper.players.internal.PlayerController.PlayerResponse;
import java.util.List;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpTool.McpAnnotations;
import org.springframework.stereotype.Component;

/**
 * The MCP tools beside {@link PlayerController}: the Players (ADR 0025). Their descriptions are
 * read by a model, so they are in English only.
 */
@Component
class PlayerTools {

    private final PlayerController controller;

    PlayerTools(PlayerController controller) {
        this.controller = controller;
    }

    @McpTool(
            name = "list_players",
            title = "List the Players",
            description = "Every Player, by name. A Player is a person who takes part in Plays, whether or not they"
                    + " have an Account. Names are as people typed them, and never translated.",
            annotations = @McpAnnotations(readOnlyHint = true, destructiveHint = false, openWorldHint = false))
    PlayerList listPlayers() {
        return new PlayerList(controller.list());
    }

    record PlayerList(List<PlayerResponse> players) {}
}
