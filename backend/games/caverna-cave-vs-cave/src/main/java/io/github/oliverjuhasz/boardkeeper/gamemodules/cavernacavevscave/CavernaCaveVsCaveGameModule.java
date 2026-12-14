package io.github.oliverjuhasz.boardkeeper.gamemodules.cavernacavevscave;

import io.github.oliverjuhasz.boardkeeper.gameapi.Expansion;
import io.github.oliverjuhasz.boardkeeper.gameapi.ScoreCategory;
import io.github.oliverjuhasz.boardkeeper.gameapi.ScorePad;
import io.github.oliverjuhasz.boardkeeper.gameapi.Solo;
import io.github.oliverjuhasz.boardkeeper.gameapi.StandardGameModule;
import io.github.oliverjuhasz.boardkeeper.gameapi.Variant;
import java.util.List;
import java.util.UUID;

/**
 * The Game Module for Caverna: Cave vs Cave (Lookout Games, 2016), with its expansion Era II: The
 * Iron Age (2018).
 *
 * <p>The rules are those of the publisher's rulebook of the Big Box edition (2021), which holds
 * both, and says that "no rules have been changed since the original release": "Play Modes" on
 * page 1, "Game End" on page 6, era II's "Game End" and "The Solo Game" on page 9, and the Quick
 * Start and Short Game variants on pages 10 to 13. The rows follow the scoring pad pictured on
 * page 9.
 *
 * <ul>
 *   <li>The game is "for 1-2 players". Era I is the base game; era II, "which is considered an
 *       expansion", adds four rounds to it, and is an Expansion here.
 *   <li>Era I scores "the victory points printed on the face-up rooms in your cave", and "the
 *       amount of gold you have"; nothing else is worth points. A player can have "up to 19
 *       gold", on the goods track. These are the upper half of the pad.
 *   <li>Era II scores both cave boards on the lower half of the pad: "the values of all of your
 *       rooms, including the rooms you scored in era I", "1 victory point for each weapon, and
 *       0.5 victory points for each iron and for each gold". The goods track holds at most 19
 *       weapons, 9 iron and 19 gold. The final score is era I's and era II's together.
 *   <li>The rulebook says of the half points: "Do not round: half victory points are possible."
 *       Board Keeper's scores are whole numbers, so iron and gold share one row, of half their
 *       number rounded down, at most 14. Rounding down never puts two players in another order,
 *       and a tie it makes is left to the recorder anyway, whose explanation says that a half
 *       point decides it first.
 *   <li>Era II can be played without era I, in two variants, which are a Variant here, only with
 *       the Expansion: in the Quick Start variant era I's rooms are drafted, and in the Short Game
 *       variant era I is skipped. In both, "Leave the upper part of the scoring pad empty. Your
 *       era II score is your final score."
 *   <li>"In case of a tie, the player who has built the single highest-value room tile wins.
 *       [...] Continue comparing rooms of next highest value until you resolve the tie. In the
 *       highly unlikely event that this does not resolve the tie, the game ends in a draw." Era
 *       II uses the same rule. The rooms are not on the pad, so the recorder is asked who won a
 *       tie.
 *   <li>The solo game has a goal: "Score at least 50 victory points" in era I, and "more than 180
 *       victory points" with era II. A Solo Play is recorded for score only, from which whether
 *       it reached the goal can be read. The rulebook describes the solo game after a game of era
 *       I only, not with the Quick Start or Short Game variant; that is not checked.
 *   <li>Every room scores the points printed on it (the appendix, pages 15 and 16), so nothing
 *       else needs counting.
 * </ul>
 */
public final class CavernaCaveVsCaveGameModule extends StandardGameModule {

    /** Stored with every Play recorded through this module. Never change it (ADR 0012). */
    public static final UUID ID = UUID.fromString("b8975ff9-2cb1-4da6-9f35-dfd16136aa72");

    public static final String KEY = "caverna-cave-vs-cave";

    /** The expansion Era II: The Iron Age. */
    public static final String ERA_II = "eraII";

    /** The Variant "how era I was played", with era II: played, or one of the two variants without it. */
    public static final String ERA_I = "eraI";

    /** Era I was played before era II, as usual. */
    public static final String PLAYED = "played";

    private static final ScorePad PAD = new ScorePad(
            1,
            2,
            List.of(new Variant.Choice(ERA_I, List.of(PLAYED, "quickStart", "shortGame")).onlyWhen(ERA_II, Expansion.WITH)),
            // In the order of the scoring pad: era I's half, then era II's.
            List.of(
                    ScoreCategory.of("roomsEraI").onlyWhen(ERA_I, PLAYED),
                    ScoreCategory.of("goldEraI").atMost(19).onlyWhen(ERA_I, PLAYED),
                    ScoreCategory.of("roomsEraII").onlyWhen(ERA_II, Expansion.WITH),
                    ScoreCategory.of("weapons").atMost(19).onlyWhen(ERA_II, Expansion.WITH),
                    ScoreCategory.of("ironAndGold").atMost(14).onlyWhen(ERA_II, Expansion.WITH)),
            List.of(),
            // The rooms, which decide a tie, are not on the pad.
            true,
            Solo.forScoreOnly(),
            List.of(new Expansion(ERA_II)),
            // Won in one way: on points.
            List.of());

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
