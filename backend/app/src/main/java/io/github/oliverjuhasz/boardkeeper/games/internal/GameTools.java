package io.github.oliverjuhasz.boardkeeper.games.internal;

import io.github.oliverjuhasz.boardkeeper.access.CurrentAccount;
import io.github.oliverjuhasz.boardkeeper.gameapi.GameModule;
import io.github.oliverjuhasz.boardkeeper.gameapi.RecordingMode;
import io.github.oliverjuhasz.boardkeeper.games.Game;
import io.github.oliverjuhasz.boardkeeper.games.GameModules;
import io.github.oliverjuhasz.boardkeeper.games.Games;
import io.github.oliverjuhasz.boardkeeper.games.internal.GameController.GameRequest;
import io.github.oliverjuhasz.boardkeeper.games.internal.GameController.GameResponse;
import io.github.oliverjuhasz.boardkeeper.games.internal.GameModuleController.GameModuleResponse;
import io.github.oliverjuhasz.boardkeeper.language.Language;
import io.github.oliverjuhasz.boardkeeper.problems.Problem;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpTool.McpAnnotations;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

/**
 * The MCP tools beside {@link GameController} and {@link GameModuleController}: the catalogue of
 * Games, and how each Game's Plays are recorded (ADR 0025). Their descriptions are read by a model,
 * so they are in English only.
 */
@Component
class GameTools {

    private static final String NAME =
            "The Game's name, at most " + Games.MAX_NAME_LENGTH + " characters. No other Game may have it.";
    private static final String COOPERATIVE =
            "Whether its Players usually win or lose together, against the game";
    private static final String RECORDING_MODE =
            "How its Plays are usually recorded: POINTS for scores, WINNER_ONLY for only who won";
    private static final String LOWEST_SCORE_WINS = "Whether the lowest score usually wins, as in golf";

    private final GameController controller;
    private final Games games;
    private final GameModules gameModules;

    GameTools(GameController controller, Games games, GameModules gameModules) {
        this.controller = controller;
        this.games = games;
        this.gameModules = gameModules;
    }

    @McpTool(
            name = "list_games",
            title = "List the Games",
            description = "The catalogue of Games, by name. A Game is a board game as a product, such as Calico."
                    + " \"names\" gives the name each Game is shown under, by its id: a Game with a Game Module of"
                    + " its own goes by the module's name for it in the Account's language.",
            annotations = @McpAnnotations(readOnlyHint = true, destructiveHint = false, openWorldHint = false))
    GameList listGames() {
        List<GameResponse> list = controller.list();
        return new GameList(list, games.names(list.stream().map(GameResponse::id).toList(), Set.of(), language()));
    }

    @McpTool(
            name = "describe_score_pad",
            title = "Describe a Game's Score Pad",
            description = "How a Play of a Game is recorded: how many Players can take part, its Expansions,"
                    + " Variants and Player Setup, the rows of its Score Pad (its Score Categories), its Victory"
                    + " Types, whether it is Cooperative or played alone, and whether it has points at all"
                    + " (\"hasPoints\"). Read it before recording a Play."
                    + " \"names\" gives what every key is called, as \"<module key>.category.<key>\","
                    + " \"<module key>.variant.<key>\" and so on, and the Game's name by its id.",
            annotations = @McpAnnotations(readOnlyHint = true, destructiveHint = false, openWorldHint = false))
    ScorePadAnswer describeScorePad(@McpToolParam(description = "The Game's id") UUID gameId) {
        Game game = games.find(gameId).orElseThrow(() -> Problem.notFound("games.notFound"));
        GameModule module = gameModules
                .byId(game.gameModuleId())
                .orElseThrow(() -> Problem.unprocessable("plays.gameModuleMissing"));
        return new ScorePadAnswer(
                controller.toResponse(game),
                GameModuleResponse.from(module),
                games.names(List.of(gameId), List.of(module.id()), language()));
    }

    @McpTool(
            name = "add_game",
            title = "Add a Game",
            description = "Adds a Game to the catalogue, for a board game that isn't there yet: check list_games"
                    + " first. A Game added this way is scored by the Generic Module, which records only totals or"
                    + " only the winner. Its defaults say how its Plays are usually recorded.",
            annotations = @McpAnnotations(destructiveHint = false, openWorldHint = false))
    GameAnswer addGame(
            @McpToolParam(description = NAME) String name,
            @McpToolParam(description = COOPERATIVE) boolean cooperative,
            @McpToolParam(description = RECORDING_MODE) RecordingMode recordingMode,
            @McpToolParam(description = LOWEST_SCORE_WINS) boolean lowestScoreWins) {
        return answer(controller.create(new GameRequest(name, cooperative, recordingMode, lowestScoreWins)));
    }

    @McpTool(
            name = "change_game",
            title = "Change a Game",
            description = "Renames a Game, and changes how its Plays are usually recorded. Give every value, also"
                    + " those that stay the same. Not for a Game with a Game Module of its own.",
            annotations = @McpAnnotations(idempotentHint = true, openWorldHint = false))
    GameAnswer changeGame(
            @McpToolParam(description = "The Game's id") UUID gameId,
            @McpToolParam(description = NAME) String name,
            @McpToolParam(description = COOPERATIVE) boolean cooperative,
            @McpToolParam(description = RECORDING_MODE) RecordingMode recordingMode,
            @McpToolParam(description = LOWEST_SCORE_WINS) boolean lowestScoreWins) {
        return answer(controller.update(gameId, new GameRequest(name, cooperative, recordingMode, lowestScoreWins)));
    }

    @McpTool(
            name = "remove_game",
            title = "Remove a Game",
            description = "Removes a Game from the catalogue for good. Only a Game without Plays and without a Game"
                    + " Module of its own can be removed. Ask the person before you do it.",
            annotations = @McpAnnotations(idempotentHint = true, openWorldHint = false))
    Removed removeGame(@McpToolParam(description = "The Game's id") UUID gameId) {
        controller.remove(gameId);
        return new Removed(gameId);
    }

    private GameAnswer answer(GameResponse game) {
        return new GameAnswer(game, games.names(List.of(game.id()), Set.of(), language()));
    }

    private static Language language() {
        return CurrentAccount.ofThisRequest().orElseThrow().language();
    }

    record GameList(List<GameResponse> games, Map<String, String> names) {}

    record ScorePadAnswer(GameResponse game, GameModuleResponse gameModule, Map<String, String> names) {}

    record GameAnswer(GameResponse game, Map<String, String> names) {}

    /** The API answers a removal with nothing; an agent is told which Game went. */
    record Removed(UUID removedGameId) {}
}
