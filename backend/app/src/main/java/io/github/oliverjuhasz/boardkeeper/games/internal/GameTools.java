package io.github.oliverjuhasz.boardkeeper.games.internal;

import io.github.oliverjuhasz.boardkeeper.access.CurrentAccount;
import io.github.oliverjuhasz.boardkeeper.gameapi.GameModule;
import io.github.oliverjuhasz.boardkeeper.games.Game;
import io.github.oliverjuhasz.boardkeeper.games.GameModules;
import io.github.oliverjuhasz.boardkeeper.games.Games;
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
                    + " Types, and whether it is Cooperative or played alone. Read it before recording a Play."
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

    private static Language language() {
        return CurrentAccount.ofThisRequest().orElseThrow().language();
    }

    record GameList(List<GameResponse> games, Map<String, String> names) {}

    record ScorePadAnswer(GameResponse game, GameModuleResponse gameModule, Map<String, String> names) {}
}
