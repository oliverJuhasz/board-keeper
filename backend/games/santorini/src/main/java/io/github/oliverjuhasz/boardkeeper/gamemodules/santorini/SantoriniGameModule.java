package io.github.oliverjuhasz.boardkeeper.gamemodules.santorini;

import io.github.oliverjuhasz.boardkeeper.gameapi.Expansion;
import io.github.oliverjuhasz.boardkeeper.gameapi.PlayerSetupChoice;
import io.github.oliverjuhasz.boardkeeper.gameapi.ScorePad;
import io.github.oliverjuhasz.boardkeeper.gameapi.StandardGameModule;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * The Game Module for Santorini (Roxley Games, 2016), with its Golden Fleece expansion.
 *
 * <p>The rules are those of the publisher's rulebook of 14 August 2016: "Winning the Game" on page
 * 1, "Setup God Powers" and "Using God Powers" on page 2, the God Powers on pages 2 to 4, the
 * Heroes on page 5, and "3 &amp; 4 Players" on page 6. Pages 4 and 5 are "sold separately with the
 * Golden Fleece expansion".
 *
 * <ul>
 *   <li>Santorini has no points. "If one of your Workers moves up on top of level 3 during your
 *       turn, you instantly win!", and "If you are unable to" move and then build, "you lose".
 *       Some God Powers have a "Win Condition" of their own. So a Play is recorded with only its
 *       winner, and can't be switched to points. There is no tie, and so one winner.
 *   <li>The box is for two to four players, but here a Play has two or three. "Santorini is best
 *       as a 2-player game", and with three, "If only one player remains, they are the winner."
 *       The 4-player game is a "Team Game", in which "If any player wins, their team wins":
 *       Board Keeper has no teams, so it is left out.
 *   <li>Each player may have a God Power, the Player Setup: the Challenger "chooses God Powers
 *       equal to the number of players", so each card is played once. The box has thirty, the
 *       Simple Gods (1 to 10) and the Advanced Gods (11 to 30). Golden Fleece brings fifteen more
 *       Gods (31 to 45), and ten Heroes (46 to 55), whose powers are used "only once per game" and
 *       which a player takes instead of a God Power. They can only be chosen in a Play with Golden
 *       Fleece. Fifty-five names are easier to look through in alphabetical order, so they are
 *       offered that way, in each language. The list here follows the numbers on the cards.
 *   <li>A God Power is left open in a Play with only the rules on the front page, and in the
 *       Golden Fleece variant, where "Players do not have individual God Powers" and the Ram
 *       figure carries one for whoever touches it. Neither is recorded otherwise.
 *   <li>The rulebook's limits on which God Powers can be played together are not checked: that
 *       with three players "they must all feature" the 3-player icon, that "Hero Powers are only
 *       supported in a 2-player game", and the "Banned Matchups" of Golden Fleece. They decide
 *       how a Play is set up, not how it ends.
 * </ul>
 */
public final class SantoriniGameModule extends StandardGameModule {

    /** Stored with every Play recorded through this module. Never change it (ADR 0012). */
    public static final UUID ID = UUID.fromString("d8e0c6e3-1dbb-49fd-864c-6f41e12ac59a");

    public static final String KEY = "santorini";

    /** The Golden Fleece expansion. */
    public static final String GOLDEN_FLEECE = "goldenFleece";

    /** The Player Setup choice of a God Power, or of a Hero with Golden Fleece. */
    public static final String GOD_POWER = "godPower";

    /** The God Powers of the base game, 1 to 30: the Simple Gods, then the Advanced Gods. */
    static final List<String> GODS = List.of(
            "apollo",
            "artemis",
            "athena",
            "atlas",
            "demeter",
            "hephaestus",
            "hermes",
            "minotaur",
            "pan",
            "prometheus",
            "aphrodite",
            "ares",
            "bia",
            "chaos",
            "charon",
            "chronus",
            "circe",
            "dionysus",
            "eros",
            "hera",
            "hestia",
            "hypnus",
            "limus",
            "medusa",
            "morpheus",
            "persephone",
            "poseidon",
            "selene",
            "triton",
            "zeus");

    /** The God Powers of Golden Fleece, 31 to 45. */
    static final List<String> GOLDEN_FLEECE_GODS = List.of(
            "aeolus",
            "charybdis",
            "clio",
            "europaAndTalus",
            "gaea",
            "graeae",
            "hades",
            "harpies",
            "hecate",
            "moerae",
            "nemesis",
            "siren",
            "tartarus",
            "terpsichore",
            "urania");

    /** The Heroes of Golden Fleece, 46 to 55. */
    static final List<String> HEROES = List.of(
            "achilles",
            "adonis",
            "atalanta",
            "bellerophon",
            "heracles",
            "jason",
            "medea",
            "odysseus",
            "polyphemus",
            "theseus");

    private static final List<String> FROM_GOLDEN_FLEECE =
            Stream.concat(GOLDEN_FLEECE_GODS.stream(), HEROES.stream()).toList();

    private static final ScorePad PAD = ScorePad.winnerOnly(
            2,
            3,
            List.of(new Expansion(GOLDEN_FLEECE)),
            // No Variants.
            List.of(),
            List.of(PlayerSetupChoice.of(
                            GOD_POWER,
                            Stream.concat(GODS.stream(), FROM_GOLDEN_FLEECE.stream()).toList())
                    .eachOptionOncePerPlay()
                    .inAlphabeticalOrder()
                    .onlyWith(GOLDEN_FLEECE, FROM_GOLDEN_FLEECE)));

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
