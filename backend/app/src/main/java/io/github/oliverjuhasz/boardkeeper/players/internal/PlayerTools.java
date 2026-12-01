package io.github.oliverjuhasz.boardkeeper.players.internal;

import io.github.oliverjuhasz.boardkeeper.players.Players;
import io.github.oliverjuhasz.boardkeeper.players.internal.PlayerController.PlayerRequest;
import io.github.oliverjuhasz.boardkeeper.players.internal.PlayerController.PlayerResponse;
import java.util.List;
import java.util.UUID;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpTool.McpAnnotations;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

/**
 * The MCP tools beside {@link PlayerController}: the Players (ADR 0025). Their descriptions are
 * read by a model, so they are in English only.
 */
@Component
class PlayerTools {

    private static final String NAME = "The Player's name, as people call them, at most " + Players.MAX_NAME_LENGTH
            + " characters. No other Player may have it.";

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

    @McpTool(
            name = "create_player",
            title = "Create a Player",
            description = "Adds a Player, for someone who isn't a Player yet: check list_players first, as people are"
                    + " often already there under a name close to the one you were told.",
            annotations = @McpAnnotations(destructiveHint = false, openWorldHint = false))
    PlayerResponse createPlayer(@McpToolParam(description = NAME) String name) {
        return controller.create(new PlayerRequest(name));
    }

    @McpTool(
            name = "rename_player",
            title = "Rename a Player",
            description = "Gives a Player another name. Their Plays and statistics stay theirs.",
            annotations = @McpAnnotations(idempotentHint = true, openWorldHint = false))
    PlayerResponse renamePlayer(
            @McpToolParam(description = "The Player's id") UUID playerId,
            @McpToolParam(description = NAME) String name) {
        return controller.rename(playerId, new PlayerRequest(name));
    }

    @McpTool(
            name = "remove_player",
            title = "Remove a Player",
            description = "Removes a Player for good. Only a Player without an Account and without Plays can be"
                    + " removed. Ask the person before you do it.",
            annotations = @McpAnnotations(idempotentHint = true, openWorldHint = false))
    Removed removePlayer(@McpToolParam(description = "The Player's id") UUID playerId) {
        controller.remove(playerId);
        return new Removed(playerId);
    }

    record PlayerList(List<PlayerResponse> players) {}

    /** The API answers a removal with nothing; an agent is told which Player went. */
    record Removed(UUID removedPlayerId) {}
}
