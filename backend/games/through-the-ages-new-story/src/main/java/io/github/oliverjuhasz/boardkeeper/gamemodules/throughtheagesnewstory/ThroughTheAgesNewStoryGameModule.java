package io.github.oliverjuhasz.boardkeeper.gamemodules.throughtheagesnewstory;

import io.github.oliverjuhasz.boardkeeper.gameapi.Expansion;
import io.github.oliverjuhasz.boardkeeper.gameapi.ScoreCategory;
import io.github.oliverjuhasz.boardkeeper.gameapi.ScorePad;
import io.github.oliverjuhasz.boardkeeper.gameapi.StandardGameModule;
import io.github.oliverjuhasz.boardkeeper.gameapi.Variant;
import io.github.oliverjuhasz.boardkeeper.gameapi.VictoryType;
import java.util.List;
import java.util.UUID;

/**
 * The Game Module for Through the Ages: A New Story of Civilization (Czech Games Edition, 2015),
 * with its New Leaders and Wonders expansion. The first edition, Through the Ages: A Story of
 * Civilization (2006), is another Game with other rules.
 *
 * <p>The rules are those of the publisher's Code of Laws: "Game Flow" on page 1, "Resign" on page
 * 4 and "Losing science or culture" on page 11. The Handbook says the same under "The Full Game",
 * from page 22, and has the rules of the shorter ways to play: "End of Your First Game" on page 21
 * and "Shorter Game" on page 24.
 *
 * <ul>
 *   <li>Through the Ages is for two to four players.
 *   <li>"The player with the most culture points is the winner." There is no score pad in the box.
 *       The culture track shows the points scored during the game, and "Then it is time for the
 *       final scoring": the Age III events that are left, and "Any end-of-game bonuses". So the
 *       pad has two rows, the points on the track before the final scoring and those that the
 *       final scoring adds. "Science and culture points can never go below zero."
 *   <li>"If there is a tie, the tied players share the victory."
 *   <li>The Handbook has two shorter ways to play, both without an Age III to play through, so
 *       which one was played is a Variant. "Your First Game" is "a shortened and simplified version
 *       of the game designed for people learning to play". The "Shorter Game" is for those who know
 *       the game: "You play only two ages, but otherwise use the full rules". Each has a final
 *       scoring of its own, whose points go in the same row. The full game is the usual one.
 *   <li>The Handbook's Peaceful Game and its Global Conflicts, which score on the culture track
 *       when an age ends, change nothing about the final scoring and are not recorded.
 *   <li>A player may resign: "Your civilization immediately leaves play. You have lost." "If there
 *       is only one player left in the game, the game ends and that player wins", before the
 *       final scoring, so that is a Victory Type of its own, recorded with its winner only. "If
 *       there are still two or more players, they continue without you": on points, whoever
 *       resigned is entered with 0 in both rows, and so comes last.
 *   <li>New Leaders and Wonders brings new cards and changes some of the old ones, but nothing
 *       about how the game is scored. Which of its parts are used, and how its leaders and
 *       wonders are mixed with those of the box, is not recorded.
 * </ul>
 */
public final class ThroughTheAgesNewStoryGameModule extends StandardGameModule {

    /** Stored with every Play recorded through this module. Never change it (ADR 0012). */
    public static final UUID ID = UUID.fromString("36cb8755-d16a-4839-b8e5-4a94f293124d");

    public static final String KEY = "through-the-ages-new-story";

    /** The New Leaders and Wonders expansion. */
    public static final String NEW_LEADERS_AND_WONDERS = "newLeadersAndWonders";

    /** The Variant "how long a game": the full game, or one of the two shorter ways to play. */
    public static final String GAME_LENGTH = "gameLength";

    /** The Victory Type of a Play that was played to the end: the most culture points win. */
    public static final String CULTURE = "culture";

    /** The Victory Type of a Play that ended because everyone but the winner had resigned. */
    public static final String RESIGNATION = "resignation";

    private static final ScorePad PAD = new ScorePad(
            2,
            4,
            // The first is the default: the full game.
            List.of(new Variant.Choice(GAME_LENGTH, List.of("fullGame", "shorterGame", "firstGame"))),
            List.of(ScoreCategory.of("cultureTrack"), ScoreCategory.of("finalScoring")),
            // Nothing breaks a tie: the victory is shared.
            List.of(),
            false,
            // Not played alone.
            null,
            List.of(new Expansion(NEW_LEADERS_AND_WONDERS)),
            List.of(VictoryType.onPoints(CULTURE), VictoryType.outright(RESIGNATION)));

    @Override
    public UUID id() {
        return ID;
    }

    @Override
    public String key() {
        return KEY;
    }

    @Override
    public ScorePad scorePad() {
        return PAD;
    }
}
