package io.github.oliverjuhasz.boardkeeper.rulebooks.internal;

import io.github.oliverjuhasz.boardkeeper.access.CurrentAccount;
import io.github.oliverjuhasz.boardkeeper.games.Games;
import io.github.oliverjuhasz.boardkeeper.language.Language;
import io.github.oliverjuhasz.boardkeeper.problems.Problem;
import io.github.oliverjuhasz.boardkeeper.rulebooks.internal.RulebookController.GameRulebooks;
import io.github.oliverjuhasz.boardkeeper.rulebooks.internal.RulebookController.RulebookMatches;
import io.github.oliverjuhasz.boardkeeper.rulebooks.internal.RulebookController.RulebookResponse;
import io.github.oliverjuhasz.boardkeeper.rulebooks.internal.RulebookController.RulebookSectionResponse;
import io.github.oliverjuhasz.boardkeeper.rulebooks.internal.RulebookController.RulebookSummary;
import io.github.oliverjuhasz.boardkeeper.rulebooks.internal.RulebookController.SectionResponse;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpTool.McpAnnotations;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/**
 * The MCP tools beside {@link RulebookController}: looking a rule up in a Game's Rulebooks
 * (ADR 0025). How to answer a question about the rules with them is in the server's instructions
 * ({@code McpServerDescription}). Their descriptions are read by a model, so they are in English only.
 */
@Component
class RulebookTools {

    /**
     * The longest text to answer with at once. An agent's app may keep a longer answer from the
     * model: Claude Code does from 25,000 tokens or 50,000 characters, and a token is about four
     * characters of English. In JSON, a text gets a little longer.
     */
    static final int LONGEST_PART = 40_000;

    private static final String PAGES = " In a text, <a id=\"page-12\"></a> marks where printed page 12 starts.";

    private final RulebookController controller;
    private final Games games;

    RulebookTools(RulebookController controller, Games games) {
        this.controller = controller;
        this.games = games;
    }

    @McpTool(
            name = "list_rulebooks",
            title = "List Rulebooks",
            description = "The Rulebooks of a Game: the rules of the Game and of its Expansions, each with its key,"
                    + " its title, its length in characters (about four to a token) and its contents. The contents"
                    + " are the keys of its sections, one to a line and indented under the section they belong to;"
                    + " a key is made from the section's heading. The titles tell which Rulebook is for an"
                    + " Expansion, and which only teaches a first game. Many Games have no Rulebooks here: without"
                    + " a Game's id, this lists the Rulebooks of every Game that has any, without contents.",
            annotations = @McpAnnotations(readOnlyHint = true, destructiveHint = false, openWorldHint = false))
    RulebookList listRulebooks(
            @McpToolParam(description = "The Game's id. Every Game if left out.", required = false) UUID gameId) {
        if (gameId == null) {
            List<GameRulebooks> all = controller.listAll();
            List<ListedRulebook> rulebooks = all.stream()
                    .flatMap(game -> game.rulebooks().stream()
                            .map(rulebook -> ListedRulebook.of(game.gameId(), rulebook, null)))
                    .toList();
            return new RulebookList(
                    rulebooks, names(all.stream().map(GameRulebooks::gameId).toList()));
        }
        List<ListedRulebook> rulebooks = controller.list(gameId).stream()
                .map(rulebook -> ListedRulebook.of(
                        gameId, rulebook, contentsOf(controller.get(gameId, rulebook.key()))))
                .toList();
        return new RulebookList(rulebooks, names(List.of(gameId)));
    }

    @McpTool(
            name = "search_rulebooks",
            title = "Search a Game's Rulebooks",
            description = "Finds what a Game's Rulebooks say about something: for each Rulebook, up to "
                    + RulebookSearch.PASSAGES_PER_RULEBOOK + " passages that hold any of the words, the best match"
                    + " first, each whole, with its section's key and heading, the headings above it and its page."
                    + " It matches words, not meanings: give a few telling words, with other words the rules might"
                    + " use for the same thing, in the language of the Rulebooks. When a passage shows what the"
                    + " rules call it, search again with that word." + PAGES,
            annotations = @McpAnnotations(readOnlyHint = true, destructiveHint = false, openWorldHint = false))
    RulebookSearchAnswer searchRulebooks(
            @McpToolParam(description = "The Game's id") UUID gameId,
            @McpToolParam(
                            description = "The words, such as \"resign quit leave game\". Only the first "
                                    + RulebookSearch.LONGEST_SEARCH + " characters count.")
                    String words) {
        return new RulebookSearchAnswer(controller.search(gameId, words), names(List.of(gameId)));
    }

    @McpTool(
            name = "read_rulebook",
            title = "Read a Rulebook",
            description = "The text of a Rulebook, or of one of its sections with every section under it, in Markdown."
                    + " A long text comes in parts: \"parts\" says how many there are, and \"page\" on which printed"
                    + " page this part starts, if the Rulebook marks its pages. Reading the Rulebooks in play whole, once, is the surest way to answer"
                    + " many questions about a Game." + PAGES,
            annotations = @McpAnnotations(readOnlyHint = true, destructiveHint = false, openWorldHint = false))
    RulebookText readRulebook(
            @McpToolParam(description = "The Game's id") UUID gameId,
            @McpToolParam(description = "The Rulebook's key, from list_rulebooks or search_rulebooks") String rulebook,
            @McpToolParam(description = "The section's key, to read only that section", required = false)
                    String section,
            @McpToolParam(description = "Which part to read, from 1. The first if left out.", required = false)
                    Integer part) {
        String title;
        String page;
        String text;
        if (section == null) {
            RulebookResponse whole = controller.get(gameId, rulebook);
            title = whole.title();
            page = whole.sections().getFirst().page();
            text = whole.text();
        } else {
            RulebookSectionResponse one = controller.section(gameId, rulebook, section);
            title = one.title();
            page = one.section().page();
            text = one.text();
        }
        List<String> parts = TextParts.of(text, LONGEST_PART);
        int number = part == null ? 1 : part;
        if (number < 1 || number > parts.size()) {
            throw new Problem(HttpStatus.BAD_REQUEST, "request.invalid");
        }
        String before = String.join("", parts.subList(0, number - 1));
        return new RulebookText(
                rulebook,
                title,
                section,
                Rulebook.pageAfter(before, page),
                number,
                parts.size(),
                parts.get(number - 1),
                names(List.of(gameId)));
    }

    /**
     * The contents as an agent gets them: only the keys, which can be read as the headings they are
     * made from. A thick Rulebook has hundreds of sections, and as the API lists them they would take
     * the agent about five times as many tokens.
     */
    private static String contentsOf(RulebookResponse rulebook) {
        int outermost = rulebook.sections().stream()
                .mapToInt(SectionResponse::level)
                .min()
                .orElse(1);
        return rulebook.sections().stream()
                .map(section -> "  ".repeat(section.level() - outermost) + section.key())
                .collect(Collectors.joining("\n"));
    }

    private Map<String, String> names(List<UUID> gameIds) {
        Language language = CurrentAccount.ofThisRequest().orElseThrow().language();
        return games.names(gameIds, Set.of(), language);
    }

    record RulebookList(List<ListedRulebook> rulebooks, Map<String, String> names) {}

    record ListedRulebook(UUID gameId, String key, String title, int characters, String contents) {

        static ListedRulebook of(UUID gameId, RulebookSummary rulebook, String contents) {
            return new ListedRulebook(gameId, rulebook.key(), rulebook.title(), rulebook.characters(), contents);
        }
    }

    record RulebookSearchAnswer(List<RulebookMatches> rulebooks, Map<String, String> names) {}

    record RulebookText(
            String rulebook,
            String title,
            String section,
            String page,
            int part,
            int parts,
            String text,
            Map<String, String> names) {}
}
