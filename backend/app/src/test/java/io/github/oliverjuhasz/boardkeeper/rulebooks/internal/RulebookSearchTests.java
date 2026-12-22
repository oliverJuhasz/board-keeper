package io.github.oliverjuhasz.boardkeeper.rulebooks.internal;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.oliverjuhasz.boardkeeper.rulebooks.internal.RulebookSearch.Passage;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class RulebookSearchTests {

    private static final Rulebook COMPLETE = Rulebook.of("complete", "Complete", """
            # Complete

            ## Contents

            - [Leaving](#leaving)
            - [Resign or stay](#resign-or-stay)

            ## Leaving

            <a id="page-4"></a>

            ### Resign or stay

            You may leave the game at the start of your turn.

            ### Pay

            Leave a coin.

            ## The end

            Whoever has the most coins wins the game.
            """);

    private static final Rulebook TEACHING = Rulebook.of("teaching", "Teaching", """
            # Teaching

            ## A bad day

            Resigning is no shame. Everybody resigns once. Whoever resigned can resign again.
            """);

    private final RulebookSearch search = new RulebookSearch(List.of(COMPLETE, TEACHING));

    @Test
    void eachRulebookAnswersForItself() {
        Map<Rulebook, List<Passage>> found = search.search("resign");

        assertThat(found.keySet()).containsExactly(COMPLETE, TEACHING);
        assertThat(keys(found.get(COMPLETE))).containsExactly("resign-or-stay");
        assertThat(keys(found.get(TEACHING))).containsExactly("a-bad-day");
    }

    @Test
    void aPassageComesWithItsPageAndIsWhole() {
        Passage passage = search.search("resign").get(COMPLETE).getFirst();

        assertThat(passage.page()).isEqualTo("4");
        assertThat(passage.text()).isEqualTo("You may leave the game at the start of your turn.");
    }

    @Test
    void anotherFormOfAWordIsFoundToo() {
        assertThat(keys(search.search("coins").get(COMPLETE))).containsExactlyInAnyOrder("pay", "the-end");
        assertThat(search.search("RESIGNED")).containsKeys(COMPLETE, TEACHING);
    }

    @Test
    void anyOfTheWordsIsEnoughAndTheHeadingsAboveCount() {
        assertThat(keys(search.search("quit bankrupt leaving").get(COMPLETE))).contains("resign-or-stay", "pay");
    }

    @Test
    void theContentsAreNotFound() {
        assertThat(keys(search.search("resign stay leaving").get(COMPLETE))).doesNotContain("contents");
    }

    @Test
    void nothingIsFoundForWordsThatSayNothing() {
        assertThat(search.search("")).isEmpty();
        assertThat(search.search("  ?! ")).isEmpty();
        assertThat(search.search("the of and")).isEmpty();
        assertThat(search.search("zeppelin")).isEmpty();
    }

    @Test
    void aWholePageOfWordsIsCutShort() {
        assertThat(search.search("zeppelin ".repeat(2_000) + "resign")).isEmpty();
    }

    @Test
    void aLongSectionIsFoundByThePassageThatMatches() {
        String filler = "Nothing to see here.\n\n".repeat(400);
        Rulebook rulings = Rulebook.of("rulings", "Rulings", filler + "<a id=\"page-9\"></a>\n\n" + filler + "Ties are shared.");

        List<Passage> found = new RulebookSearch(List.of(rulings)).search("ties").get(rulings);

        assertThat(found).singleElement().satisfies(passage -> {
            assertThat(passage.text()).endsWith("Ties are shared.").hasSizeLessThanOrEqualTo(RulebookSearch.LONGEST_PASSAGE);
            assertThat(passage.page()).isEqualTo("9");
        });
    }

    private static List<String> keys(List<Passage> passages) {
        return passages.stream().map(passage -> passage.section().key()).toList();
    }
}
