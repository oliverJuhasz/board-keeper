package io.github.oliverjuhasz.boardkeeper.plays.internal;

import io.github.oliverjuhasz.boardkeeper.access.CurrentAccount;
import io.github.oliverjuhasz.boardkeeper.gameapi.RecordingMode;
import io.github.oliverjuhasz.boardkeeper.games.Game;
import io.github.oliverjuhasz.boardkeeper.games.Games;
import io.github.oliverjuhasz.boardkeeper.players.Player;
import io.github.oliverjuhasz.boardkeeper.players.Players;
import io.github.oliverjuhasz.boardkeeper.plays.Plays;
import io.github.oliverjuhasz.boardkeeper.plays.internal.PlayController.GroupEntryRequest;
import io.github.oliverjuhasz.boardkeeper.plays.internal.PlayController.NewPlayRequest;
import io.github.oliverjuhasz.boardkeeper.plays.internal.PlayController.PlayHistoryResponse;
import io.github.oliverjuhasz.boardkeeper.plays.internal.PlayController.PlayPreviewRequest;
import io.github.oliverjuhasz.boardkeeper.plays.internal.PlayController.PlayPreviewResponse;
import io.github.oliverjuhasz.boardkeeper.plays.internal.PlayController.PlayResponse;
import io.github.oliverjuhasz.boardkeeper.plays.internal.PlayController.PlayerEntryRequest;
import io.github.oliverjuhasz.boardkeeper.plays.internal.PlayController.PreviewResultResponse;
import io.github.oliverjuhasz.boardkeeper.problems.Problem;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpTool.McpAnnotations;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

/**
 * The MCP tools beside {@link PlayController}: the Plays (ADR 0025). Their descriptions are read by
 * a model, so they are in English only.
 *
 * <p>The tools that take a Play take it as {@link PlayInput} rather than as the API's
 * {@link NewPlayRequest}, for two reasons. An agent gives no id for a Play: the server assigns one,
 * so a retried call can't lose a Play to a reused id. And Spring AI's schema generator makes every
 * field it finds a description for a required one, where {@code @McpToolParam} can say otherwise.
 */
@Component
class PlayTools {

    private static final String NAMES = " \"names\" gives the name of each Game by its id, and what the keys of"
            + " its Game Module are called, as \"<module key>.category.<key>\", \"<module key>.variant.<key>\" and"
            + " so on, in the Account's language.";

    private static final String HOW_TO_RECORD = " Read the Game's Score Pad with describe_score_pad first: it names"
            + " the keys of its Score Categories, Variants, Expansions, Player Setup and Victory Types.";

    private final PlayController controller;
    private final Games games;
    private final Players players;

    PlayTools(PlayController controller, Games games, Players players) {
        this.controller = controller;
        this.games = games;
        this.players = players;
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
        CurrentAccount account = account();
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
        CurrentAccount account = account();
        PlayResponse play = controller.get(account, playId);
        return new PlayAnswer(play, names(List.of(play), account));
    }

    @McpTool(
            name = "preview_play",
            title = "Preview a Play",
            description = "Works out how a Play would end, without recording it: each Player's total, Placing and"
                    + " whether they won, and the group's result in a Cooperative Play. Call it with the Play you"
                    + " are about to record, and show the person the outcome before you record it. When"
                    + " \"tieForRecorder\" names Players, they are tied for first place in a way the scores can't"
                    + " decide: ask the person who won, and mark that Player as \"winner\", or several to share"
                    + " the win." + HOW_TO_RECORD + " \"names\" gives the names of the Players by their ids.",
            annotations = @McpAnnotations(readOnlyHint = true, destructiveHint = false, openWorldHint = false))
    PlayPreviewAnswer previewPlay(@McpToolParam(description = "The Play, as for record_play") PlayInput play) {
        Game game = games.find(play.gameId()).orElseThrow(() -> Problem.notFound("games.notFound"));
        NewPlayRequest request = play.toRequest();
        PlayPreviewResponse preview = controller.preview(new PlayPreviewRequest(
                game.gameModuleId(),
                request.recordingMode(),
                request.setup(),
                request.victoryType(),
                request.players(),
                request.group()));
        Map<String, String> names = new TreeMap<>();
        players.find(preview.results().stream().map(PreviewResultResponse::playerId).toList())
                .forEach((id, player) -> names.put(id.toString(), player.name()));
        return new PlayPreviewAnswer(preview, names);
    }

    @McpTool(
            name = "record_play",
            title = "Record a Play",
            description = "Records a Play that was played to the end. The Game's Game Module works out the Results"
                    + " from what you enter, and refuses what doesn't fit its Score Pad with the code"
                    + " plays.invalidEntry and a reason. Preview it first with preview_play, and settle a tie the"
                    + " scores can't decide by asking the person." + HOW_TO_RECORD + NAMES,
            annotations = @McpAnnotations(destructiveHint = false, openWorldHint = false))
    PlayAnswer recordPlay(@McpToolParam(description = "The Play") PlayInput play) {
        CurrentAccount account = account();
        PlayResponse recorded = controller.record(account, play.toRequest());
        return new PlayAnswer(recorded, names(List.of(recorded), account));
    }

    @McpTool(
            name = "change_play",
            title = "Change a Play",
            description = "Replaces everything that was entered for a Play, and works out its Results again. Give"
                    + " the whole Play, also what stays the same: read it with show_play first. Its Game can't"
                    + " change. You may change it only if its \"canChange\" says so." + NAMES,
            annotations = @McpAnnotations(idempotentHint = true, openWorldHint = false))
    PlayAnswer changePlay(
            @McpToolParam(description = "The Play's id") UUID playId,
            @McpToolParam(description = "The Play as it should be") PlayInput play) {
        CurrentAccount account = account();
        PlayResponse changed = controller.change(account, playId, play.toRequest());
        return new PlayAnswer(changed, names(List.of(changed), account));
    }

    @McpTool(
            name = "delete_play",
            title = "Delete a Play",
            description = "Deletes a Play for good, with its Results. You may delete it only if its \"canChange\""
                    + " says so. Ask the person before you do it.",
            annotations = @McpAnnotations(idempotentHint = true, openWorldHint = false))
    Deleted deletePlay(@McpToolParam(description = "The Play's id") UUID playId) {
        controller.delete(account(), playId);
        return new Deleted(playId);
    }

    @McpTool(
            name = "recalculate_play",
            title = "Recalculate a Play",
            description = "Works out a Play's Results again with the Game Module that scored it, as the module is"
                    + " now, and keeps the new Results if they differ; \"changed\" says whether they did. A Play"
                    + " the module refuses now keeps its Results, and the answer is plays.invalidEntry. You may"
                    + " recalculate a Play only if its \"canChange\" says so." + NAMES,
            annotations = @McpAnnotations(idempotentHint = true, openWorldHint = false))
    RecalculationAnswer recalculatePlay(@McpToolParam(description = "The Play's id") UUID playId) {
        CurrentAccount account = account();
        PlayController.RecalculationResponse recalculated = controller.recalculate(account, playId);
        return new RecalculationAnswer(
                recalculated.changed(), recalculated.play(), names(List.of(recalculated.play()), account));
    }

    private Map<String, String> names(List<PlayResponse> plays, CurrentAccount account) {
        return games.names(
                plays.stream().map(play -> play.game().id()).toList(),
                plays.stream().map(PlayResponse::gameModuleId).toList(),
                account.language());
    }

    private static CurrentAccount account() {
        return CurrentAccount.ofThisRequest().orElseThrow();
    }

    /** A Play as an agent describes it: the API's {@link NewPlayRequest}, without the id. */
    record PlayInput(
            @McpToolParam(description = "The Game's id") UUID gameId,
            @McpToolParam(
                            description = "The day it was played, as YYYY-MM-DD: today in the person's own time zone"
                                    + " unless they say otherwise. Ask if you aren't sure. Not later than today.")
                    LocalDate playedOn,
            @McpToolParam(
                            required = false,
                            description = "Where it was played, in the person's own words, at most "
                                    + Plays.MAX_LOCATION_LENGTH + " characters")
                    String location,
            @McpToolParam(
                            required = false,
                            description = "Anything the person wants to remember about it, at most "
                                    + Plays.MAX_NOTES_LENGTH + " characters")
                    String notes,
            @McpToolParam(
                            description = "POINTS to record scores, WINNER_ONLY to record only who won. A Game whose"
                                    + " Score Pad has \"hasPoints\": false is always recorded with WINNER_ONLY.")
                    RecordingMode recordingMode,
            @McpToolParam(
                            required = false,
                            description = "The Setup, by key: for each Variant, the option chosen, or \"true\" or"
                                    + " \"false\" for an on/off Variant, and \"true\" or \"false\" for each"
                                    + " Expansion. Leave a Variant out for its default. For a Game scored by the"
                                    + " Generic Module, the on/off Variants are \"cooperative\" and"
                                    + " \"lowestScoreWins\": give the Game's own, unless the person says this Play"
                                    + " was different.")
                    Map<String, String> setup,
            @McpToolParam(
                            required = false,
                            description = "How the Play was won: the key of one of the Game's Victory Types. Only for"
                                    + " a Game that can be won in more than one way, and not for a Solo Play. A"
                                    + " Victory Type not on points is recorded with WINNER_ONLY and one winner.")
                    String victoryType,
            @McpToolParam(
                            description = "Who played, at most " + Plays.MAX_PLAYERS + ", in the order the person"
                                    + " wants them listed, and what each got")
                    List<PlayerInput> players,
            @McpToolParam(required = false, description = "For a Cooperative Play: how it ended for the group")
                    GroupInput group) {

        NewPlayRequest toRequest() {
            return new NewPlayRequest(
                    null,
                    gameId,
                    playedOn,
                    location,
                    notes,
                    recordingMode,
                    setup == null ? Map.of() : setup,
                    victoryType,
                    players == null ? null : players.stream().map(PlayerInput::toRequest).toList(),
                    group == null ? null : new GroupEntryRequest(group.won(), group.scores()));
        }
    }

    /** One Player's part in a {@link PlayInput}. */
    record PlayerInput(
            @McpToolParam(description = "The Player's id") UUID playerId,
            @McpToolParam(
                            required = false,
                            description = "The value for each Score Category, by its key. The Generic Module has one,"
                                    + " \"total\". Leave it out when only the winner is recorded.")
                    Map<String, Integer> scores,
            @McpToolParam(
                            required = false,
                            description = "Whether this Player won. With WINNER_ONLY, mark every winner: only one"
                                    + " for a Game whose Score Pad has \"hasPoints\": false, and for a Victory Type"
                                    + " not on points. With POINTS, only to settle a tie for first place that"
                                    + " preview_play names in \"tieForRecorder\", once the person has said who won"
                                    + " it.")
                    Boolean winner,
            @McpToolParam(
                            required = false,
                            description = "The Player Setup, such as their Wonder: for each of the Game's Player"
                                    + " Setup choices, by its key, the option chosen. Leave out a choice nobody"
                                    + " made.")
                    Map<String, String> setup) {

        PlayerEntryRequest toRequest() {
            return new PlayerEntryRequest(playerId, scores, Boolean.TRUE.equals(winner), setup);
        }
    }

    /** How a Cooperative Play ended for the group, in a {@link PlayInput}. */
    record GroupInput(
            @McpToolParam(description = "Whether the group won") boolean won,
            @McpToolParam(
                            required = false,
                            description = "The group's value for each Score Category, by its key. Leave it out when"
                                    + " no score is recorded.")
                    Map<String, Integer> scores) {}

    record PlayHistoryAnswer(List<PlayResponse> plays, String next, Map<String, String> names) {}

    record PlayAnswer(PlayResponse play, Map<String, String> names) {}

    record PlayPreviewAnswer(PlayPreviewResponse preview, Map<String, String> names) {}

    record RecalculationAnswer(boolean changed, PlayResponse play, Map<String, String> names) {}

    /** The API answers a deletion with nothing; an agent is told which Play went. */
    record Deleted(UUID deletedPlayId) {}
}
