package io.github.oliverjuhasz.boardkeeper.rulebooks.internal;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** How a Rulebook's Markdown is divided into sections. */
class RulebookTests {

    @Test
    void aSectionHasItsOwnTextAndEverythingUnderIt() {
        Rulebook rulebook = rulebook("""
                # The Game

                Welcome.

                ## Your turn

                Do two things.

                ### Draw

                Take a card.

                ## The end

                Count.
                """);

        assertThat(rulebook.sections()).extracting(Section::key).containsExactly("the-game", "your-turn", "draw", "the-end");
        Section turn = rulebook.section("your-turn").orElseThrow();
        assertThat(turn.level()).isEqualTo(2);
        assertThat(turn.ownText()).isEqualTo("Do two things.");
        assertThat(turn.text()).isEqualTo("## Your turn\n\nDo two things.\n\n### Draw\n\nTake a card.");
        assertThat(rulebook.section("the-end").orElseThrow().text()).isEqualTo("## The end\n\nCount.");
    }

    @Test
    void theTitleIsNotAmongTheHeadingsAboveASection() {
        Rulebook rulebook = rulebook("# The Game\n\n## Your turn\n\n### Draw\n\n#### Twice\n\nOh.");

        assertThat(rulebook.section("twice").orElseThrow().above()).containsExactly("Your turn", "Draw");
        assertThat(rulebook.section("your-turn").orElseThrow().above()).isEmpty();
    }

    @Test
    void severalHeadingsOfTheFirstLevelAreChaptersAndNoTitle() {
        Rulebook rulebook = rulebook("# Base game\n\n## Setup\n\nA.\n\n# Expansion\n\n## Setup\n\nB.");

        assertThat(rulebook.section("setup").orElseThrow().above()).containsExactly("Base game");
        assertThat(rulebook.section("setup-1").orElseThrow().above()).containsExactly("Expansion");
    }

    @Test
    void theKeysAreTheIdsThatLinksUse() {
        Rulebook rulebook = rulebook("""
                ## Handbook - *Your* First Game
                ## Winning & Losing
                ## Hit Points (HP)
                ## Előkészületek
                ## Setup
                ## Setup
                """);

        assertThat(rulebook.sections())
                .extracting(Section::key)
                .containsExactly(
                        "handbook---your-first-game",
                        "winning--losing",
                        "hit-points-hp",
                        "előkészületek",
                        "setup",
                        "setup-1");
        assertThat(rulebook.sections().getFirst().heading()).isEqualTo("Handbook - Your First Game");
    }

    @Test
    void aSectionKnowsThePrintedPageItStartsOn() {
        Rulebook rulebook = rulebook("""
                # The Game

                <a id="page-1"></a>

                ## Setup

                One.

                - A list that goes on
                  <a id="page-2"></a>
                - over the page

                ### Cards

                Two.

                <a id="page-iii"></a>

                ## The end
                """);

        assertThat(rulebook.sections()).extracting(Section::page).containsExactly(null, "1", "2", "iii");
    }

    @Test
    void whatLooksLikeAHeadingInCodeOrAQuotationDividesNothing() {
        Rulebook rulebook = rulebook("## Setup\n\n> ## Tip\n>\n> Sort the cards.\n\n```\n# no heading\n```\n\n## Tip\n\nEnd.");

        assertThat(rulebook.sections()).extracting(Section::key).containsExactly("setup", "tip-1");
        assertThat(rulebook.section("setup").orElseThrow().text()).contains("Sort the cards.", "# no heading");
    }

    @Test
    void aTextWithoutHeadingsIsOneSectionUnderTheTitle() {
        Rulebook rulebook = Rulebook.of("rulings", "Rulings", "We play that ties are shared.");

        assertThat(rulebook.sections()).singleElement().satisfies(section -> {
            assertThat(section.key()).isEqualTo("rulings");
            assertThat(section.heading()).isEqualTo("Rulings");
            assertThat(section.text()).isEqualTo("We play that ties are shared.");
        });
    }

    @Test
    void whatStandsBeforeTheFirstHeadingIsASectionToo() {
        Rulebook rulebook = Rulebook.of("rulings", "Rulings", "Ours only.\n\n## Rulings\n\nTies are shared.");

        assertThat(rulebook.sections()).extracting(Section::key).containsExactly("rulings-1", "rulings");
        assertThat(rulebook.sections().getFirst().ownText()).isEqualTo("Ours only.");
    }

    @Test
    void theMarkOfAPageBeforeTheFirstHeadingIsNoSection() {
        Rulebook rulebook = rulebook("<a id=\"page-1\"></a>\n\n# The Game\n\nWelcome.");

        assertThat(rulebook.sections()).singleElement().satisfies(section -> {
            assertThat(section.key()).isEqualTo("the-game");
            assertThat(section.page()).isEqualTo("1");
        });
    }

    private static Rulebook rulebook(String text) {
        return Rulebook.of("rules", "Rules", text);
    }
}
