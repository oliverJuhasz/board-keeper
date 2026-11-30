package io.github.oliverjuhasz.boardkeeper.plays.internal;

import io.github.oliverjuhasz.boardkeeper.access.CurrentAccount;
import io.github.oliverjuhasz.boardkeeper.games.Games;
import io.github.oliverjuhasz.boardkeeper.plays.Plays;
import io.github.oliverjuhasz.boardkeeper.plays.internal.PlayController.PlayHistoryResponse;
import io.github.oliverjuhasz.boardkeeper.plays.internal.PlayController.PlayResponse;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpTool.McpAnnotations;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

/**
 * The MCP tools beside {@link PlayController}: the Plays (ADR 0025). Their descriptions are read by
 * a model, so they are in English only.
 */
@Component
class PlayTools {

    private static final String NAMES = " \"names\" gives the name of each Game by its id, and what the keys of"
            + " its Game Module are called, as \"<module key>.category.<key>\", \"<module key>.variant.<key>\" and"
            + " so on, in the Account's language.";

    private final PlayController controller;
    private final Games games;

    PlayTools(PlayController controller, Games games) {
        this.controller = controller;
        this.games = games;
    }

    @McpTool(
            name = "play_history",
            title = "List the Plays",
            description = "The play history, newest first, a page at a time, with each Play's Results. A Play is"
                    + " one occasion on which some Players played a Game to the end. Every filter is optional:"
                    + " for the Plays of the person you help, give the playerId of who_am_i. For the next page,"
                    + " give the answer's \"next\" as \"after\" and keep the filters the same; there is no \"next\""
                    + " on the last page." + NAMES,
            annotations = @McpAnnotations(readOnlyHint = true, destructiveHint = false, openWorldHint = false))
    PlayHistoryAnswer playHistory(
            @McpToolParam(required = false, description = "Only Plays of this Game") UUID gameId,
            @McpToolParam(required = false, description = "Only Plays that all of these Players took part in")
                    Set<UUID> playerIds,
            @McpToolParam(required = false, description = "Only Plays on this day or later, as YYYY-MM-DD")
                    LocalDate from,
            @McpToolParam(required = false, description = "Only Plays on this day or earlier, as YYYY-MM-DD")
                    LocalDate to,
            @McpToolParam(required = false, description = "The \"next\" of the page before the one you want")
                    String after,
            @McpToolParam(
                            required = false,
                            description = "How many Plays a page has, at most " + Plays.MAX_PAGE_SIZE + "; "
                                    + Plays.DEFAULT_PAGE_SIZE + " if not given")
                    Integer limit) {
        CurrentAccount account = CurrentAccount.ofThisRequest().orElseThrow();
        PlayHistoryResponse history = controller.list(
                account, gameId, playerIds, from, to, after, limit == null ? Plays.DEFAULT_PAGE_SIZE : limit);
        return new PlayHistoryAnswer(history.plays(), history.next(), names(history.plays(), account));
    }

    @McpTool(
            name = "show_play",
            title = "Show a Play",
            description = "One Play with everything entered for it and its Results: each Player's scores, total,"
                    + " Placing and whether they won. \"canChange\" says whether you may change or delete it."
                    + NAMES,
            annotations = @McpAnnotations(readOnlyHint = true, destructiveHint = false, openWorldHint = false))
    PlayAnswer showPlay(@McpToolParam(description = "The Play's id") UUID playId) {
        CurrentAccount account = CurrentAccount.ofThisRequest().orElseThrow();
        PlayResponse play = controller.get(account, playId);
        return new PlayAnswer(play, names(List.of(play), account));
    }

    private Map<String, String> names(List<PlayResponse> plays, CurrentAccount account) {
        return games.names(
                plays.stream().map(play -> play.game().id()).toList(),
                plays.stream().map(PlayResponse::gameModuleId).toList(),
                account.language());
    }

    record PlayHistoryAnswer(List<PlayResponse> plays, String next, Map<String, String> names) {}

    record PlayAnswer(PlayResponse play, Map<String, String> names) {}
}
