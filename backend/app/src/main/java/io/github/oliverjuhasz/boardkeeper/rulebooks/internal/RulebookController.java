package io.github.oliverjuhasz.boardkeeper.rulebooks.internal;

import io.github.oliverjuhasz.boardkeeper.problems.Problem;
import io.github.oliverjuhasz.boardkeeper.rulebooks.internal.RulebookSearch.Passage;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Reading a Game's Rulebooks, which every signed-in Account may. They are changed in their folder only (ADR 0026). */
@RestController
@RequestMapping("/api")
@Tag(name = "Rulebooks")
class RulebookController {

    private final Rulebooks rulebooks;

    RulebookController(Rulebooks rulebooks) {
        this.rulebooks = rulebooks;
    }

    @GetMapping("/rulebooks")
    @Operation(
            summary = "List the Rulebooks of every Game that has any, by the Game's name",
            description = "Empty until whoever runs the Installation adds some.",
            operationId = "listAllRulebooks")
    List<GameRulebooks> listAll() {
        return rulebooks.gamesWithRulebooks().stream()
                .map(game -> new GameRulebooks(game.id(), list(game.id())))
                .toList();
    }

    @GetMapping("/games/{gameId}/rulebooks")
    @Operation(
            summary = "List a Game's Rulebooks by title",
            description = "Empty for a Game that this Installation has no Rulebooks of, which is every Game until"
                    + " whoever runs the Installation adds some.",
            operationId = "listRulebooks")
    List<RulebookSummary> list(@PathVariable UUID gameId) {
        return rulebooks.of(gameId).stream()
                .map(rulebook -> new RulebookSummary(
                        rulebook.key(), rulebook.title(), rulebook.text().length()))
                .toList();
    }

    @GetMapping("/games/{gameId}/rulebooks/{rulebook}")
    @Operation(summary = "A whole Rulebook, with its contents", operationId = "getRulebook")
    RulebookResponse get(
            @PathVariable UUID gameId, @Parameter(description = "The Rulebook's key") @PathVariable String rulebook) {
        Rulebook found = rulebooks.find(gameId, rulebook);
        return new RulebookResponse(
                found.key(),
                found.title(),
                found.sections().stream().map(SectionResponse::from).toList(),
                found.text());
    }

    @GetMapping("/games/{gameId}/rulebooks/{rulebook}/sections/{section}")
    @Operation(
            summary = "One section of a Rulebook, with every section under it",
            operationId = "getRulebookSection")
    RulebookSectionResponse section(
            @PathVariable UUID gameId,
            @Parameter(description = "The Rulebook's key") @PathVariable String rulebook,
            @Parameter(description = "The section's key") @PathVariable String section) {
        Rulebook found = rulebooks.find(gameId, rulebook);
        Section wanted = found.section(section).orElseThrow(() -> Problem.notFound("rulebooks.sectionNotFound"));
        return new RulebookSectionResponse(
                found.key(), found.title(), SectionResponse.from(wanted), wanted.above(), wanted.text());
    }

    @GetMapping("/games/{gameId}/rulebook-search")
    @Operation(
            summary = "Search a Game's Rulebooks for words",
            description = "Answers with the passages that match best, the best first, for each Rulebook that has any."
                    + " A passage matches with any of the words, in it or in the headings it stands under, also in"
                    + " another form of the word if it is English. A passage is as a rule what stands between one"
                    + " heading and the next.",
            operationId = "searchRulebooks")
    List<RulebookMatches> search(
            @PathVariable UUID gameId,
            @Parameter(
                            description = "What to look for. Only the first " + RulebookSearch.LONGEST_SEARCH
                                    + " characters count.")
                    @RequestParam
                    String words) {
        return rulebooks.search(gameId, words).entrySet().stream()
                .map(found -> new RulebookMatches(
                        found.getKey().key(),
                        found.getKey().title(),
                        found.getValue().stream().map(PassageResponse::from).toList()))
                .toList();
    }

    @Schema(name = "GameRulebooks", requiredProperties = {"gameId", "rulebooks"})
    record GameRulebooks(UUID gameId, List<RulebookSummary> rulebooks) {}

    @Schema(name = "RulebookSummary", requiredProperties = {"key", "title", "characters"})
    record RulebookSummary(
            @Schema(description = "What to ask for the Rulebook by, such as \"code-of-laws\"") String key,
            String title,
            @Schema(description = "How long it is, in characters") int characters) {}

    @Schema(name = "Rulebook", requiredProperties = {"key", "title", "sections", "text"})
    record RulebookResponse(
            String key,
            String title,
            @Schema(description = "Its sections, in the order they stand in the text") List<SectionResponse> sections,
            @Schema(description = "All of it, in Markdown. Where a printed page starts, it may have a mark such as"
                            + " <a id=\"page-12\"></a>.")
                    String text) {}

    @Schema(name = "RulebookSection", requiredProperties = {"key", "level", "heading"})
    record SectionResponse(
            @Schema(description = "What to ask for the section by. A link in the Rulebook's text uses it too, as"
                            + " \"#setup\".")
                    String key,
            @Schema(description = "How deep its heading is, from 1 to 6") int level,
            String heading,
            @Schema(description = "The printed page it starts on. Absent if the Rulebook doesn't mark its pages.")
                    String page) {

        static SectionResponse from(Section section) {
            return new SectionResponse(section.key(), section.level(), section.heading(), section.page());
        }
    }

    @Schema(name = "RulebookSectionText", requiredProperties = {"rulebook", "title", "section", "above", "text"})
    record RulebookSectionResponse(
            @Schema(description = "The Rulebook's key") String rulebook,
            @Schema(description = "The Rulebook's title") String title,
            SectionResponse section,
            @Schema(description = "The headings it stands under, from the outside in") List<String> above,
            @Schema(description = "The section in Markdown, with its heading and every section under it")
                    String text) {}

    @Schema(name = "RulebookMatches", requiredProperties = {"key", "title", "passages"})
    record RulebookMatches(String key, String title, List<PassageResponse> passages) {}

    @Schema(name = "RulebookPassage", requiredProperties = {"section", "heading", "above", "text"})
    record PassageResponse(
            @Schema(description = "The key of the section it is in") String section,
            @Schema(description = "That section's heading") String heading,
            @Schema(description = "The headings that section stands under, from the outside in") List<String> above,
            @Schema(description = "The printed page it starts on. Absent if the Rulebook doesn't mark its pages.")
                    String page,
            @Schema(description = "The passage in Markdown") String text) {

        static PassageResponse from(Passage passage) {
            Section section = passage.section();
            return new PassageResponse(
                    section.key(), section.heading(), section.above(), passage.page(), passage.text());
        }
    }
}
