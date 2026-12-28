package io.github.oliverjuhasz.boardkeeper.stats.internal;

import io.github.oliverjuhasz.boardkeeper.access.CurrentAccount;
import io.github.oliverjuhasz.boardkeeper.games.Games;
import io.github.oliverjuhasz.boardkeeper.language.Language;
import io.github.oliverjuhasz.boardkeeper.stats.internal.StatsController.GameRecordResponse;
import io.github.oliverjuhasz.boardkeeper.stats.internal.StatsController.GameStatsResponse;
import io.github.oliverjuhasz.boardkeeper.stats.internal.StatsController.HeadToHeadResponse;
import io.github.oliverjuhasz.boardkeeper.stats.internal.StatsController.PlayerGameStatsResponse;
import io.github.oliverjuhasz.boardkeeper.stats.internal.StatsController.PlayerSoloStatsResponse;
import io.github.oliverjuhasz.boardkeeper.stats.internal.StatsController.PlayerSummaryResponse;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpTool.McpAnnotations;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

/**
 * The MCP tools beside {@link StatsController}: the statistics of a Game and of a Player,
 * and the Head-to-head Record of two Players (ADR 0025). Their descriptions are read by a model, so they are in English only.
 */
@Component
class StatsTools {

    private static final String CATCHING_UP = " The statistics catch up with a Play a moment after it is recorded,"
            + " changed or deleted.";

    private final StatsController controller;
    private final Games games;

    StatsTools(StatsController controller, Games games) {
        this.controller = controller;
        this.games = games;
    }

    @McpTool(
            name = "game_statistics",
            title = "Statistics of a Game",
            description = "How a Game has gone: how often it was played and when last, and for each Player their"
                    + " Plays, wins, best and average score and average Placing; the average of each row of the"
                    + " Score Pad; how many Plays were won each way; and Cooperative and Solo Plays apart. Solo"
                    + " Plays count nowhere else. A Play recorded with only the winner counts in Plays and wins,"
                    + " not in scores or Placings. \"names\" gives the Game's name by its id, and what the keys"
                    + " of its Game Module are called, as \"<module key>.category.<key>\" and so on." + CATCHING_UP,
            annotations = @McpAnnotations(readOnlyHint = true, destructiveHint = false, openWorldHint = false))
    GameStatisticsAnswer gameStatistics(@McpToolParam(description = "The Game's id") UUID gameId) {
        GameStatsResponse statistics = controller.game(gameId);
        return new GameStatisticsAnswer(
                statistics, games.names(List.of(gameId), List.of(statistics.gameModuleId()), language()));
    }

    @McpTool(
            name = "player_statistics",
            title = "Statistics of a Player",
            description = "How a Player has done: their Plays, and their wins and average Placing against others;"
                    + " their Cooperative Plays, which they won or lost with the group; their Solo Plays; for each"
                    + " Game they played, the most played first, their Plays, wins, best and average score; and"
                    + " their Head-to-head Record against each Player they played against, under \"opponents\"."
                    + " \"names\" gives the name of each Game by its id." + CATCHING_UP,
            annotations = @McpAnnotations(readOnlyHint = true, destructiveHint = false, openWorldHint = false))
    PlayerStatisticsAnswer playerStatistics(@McpToolParam(description = "The Player's id") UUID playerId) {
        PlayerSummaryResponse statistics = controller.player(playerId);
        List<UUID> gameIds = Stream.concat(
                        statistics.games().stream().map(PlayerGameStatsResponse::gameId),
                        statistics.solo().stream().map(PlayerSoloStatsResponse::gameId))
                .distinct()
                .toList();
        return new PlayerStatisticsAnswer(statistics, games.names(gameIds, Set.of(), language()));
    }

    @McpTool(
            name = "head_to_head_record",
            title = "Head-to-head Record of two Players",
            description = "How a Player did against another in the Plays in which they played against each other,"
                    + " whoever else took part: how often the Player finished \"ahead\" of the opponent, \"behind\""
                    + " them or \"tied\" with them, in all and for each Game. The better Placing is ahead, so"
                    + " finishing ahead doesn't mean winning the Play. In a Play recorded with only the winner, the"
                    + " winner is ahead; one that neither of them won counts in \"plays\" only. Cooperative Plays"
                    + " don't count. \"names\" gives the name of each Game by its id." + CATCHING_UP,
            annotations = @McpAnnotations(readOnlyHint = true, destructiveHint = false, openWorldHint = false))
    HeadToHeadAnswer headToHeadRecord(
            @McpToolParam(description = "The id of the Player whose side the record is told from") UUID playerId,
            @McpToolParam(description = "The id of the Player they played against") UUID opponentId) {
        HeadToHeadResponse record = controller.headToHead(playerId, opponentId);
        List<UUID> gameIds =
                record.games().stream().map(GameRecordResponse::gameId).toList();
        return new HeadToHeadAnswer(record, games.names(gameIds, Set.of(), language()));
    }

    private static Language language() {
        return CurrentAccount.ofThisRequest().orElseThrow().language();
    }

    record GameStatisticsAnswer(GameStatsResponse statistics, Map<String, String> names) {}

    record PlayerStatisticsAnswer(PlayerSummaryResponse statistics, Map<String, String> names) {}

    record HeadToHeadAnswer(HeadToHeadResponse record, Map<String, String> names) {}
}
