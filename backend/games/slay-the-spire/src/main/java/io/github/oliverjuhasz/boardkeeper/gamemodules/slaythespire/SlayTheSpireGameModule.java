package io.github.oliverjuhasz.boardkeeper.gamemodules.slaythespire;

import io.github.oliverjuhasz.boardkeeper.gameapi.CooperativeGameModule;
import io.github.oliverjuhasz.boardkeeper.gameapi.PlayerSetupChoice;
import io.github.oliverjuhasz.boardkeeper.gameapi.RecordingMode;
import io.github.oliverjuhasz.boardkeeper.gameapi.ScorePad;
import io.github.oliverjuhasz.boardkeeper.gameapi.Variant;
import java.util.List;
import java.util.UUID;

/**
 * The Game Module for Slay the Spire: The Board Game (Contention Games, 2024).
 *
 * <p>The rules are those of the publisher's rulebook, version 2.30: "Winning &amp; Losing" on page
 * 2, "Setup" on page 4, "Ascension" on page 20 and "Act IV" on page 22.
 *
 * <ul>
 *   <li>Slay the Spire is a cooperative game for one to four players. "If players defeat the
 *       final Boss, they win the game!", and "When a player's HP is reduced to 0, they are dead
 *       and the party loses the game."
 *   <li>It has no points, so a Play is recorded with only whether the party won.
 *   <li>"Which Boss you consider to be final depends on how many Acts you want to play. You can
 *       stop playing at the end of any Act!" The Act the Play ended in is a Variant: after a
 *       victory it says how long a game the party chose, and after a defeat how far they came.
 *       Act III is the default: Act IV "must be unlocked", and is only entered with three keys.
 *   <li>Ascension makes the game harder, with thirteen levels that add up: "you must be playing
 *       with the modifiers of all previous Ascension levels". So the level is one number, a
 *       Variant from 0, which is a game without Ascension, to 13.
 *   <li>"Each player chooses a character", the Player Setup. There is one board and one deck of
 *       each of the four, so each is played once.
 *   <li>What changes nothing about who won isn't recorded: the unlocks, the keys, the
 *       achievements, and other ways to start or change a game, such as a Daily Climb.
 * </ul>
 */
public final class SlayTheSpireGameModule extends CooperativeGameModule {

    /** Stored with every Play recorded through this module. Never change it (ADR 0012). */
    public static final UUID ID = UUID.fromString("492b8ca8-7c9b-4a16-a4e4-e78d7f031bfd");

    public static final String KEY = "slay-the-spire";

    /** The Variant "the Act the Play ended in", won or lost. */
    public static final String LAST_ACT = "lastAct";

    /** The Variant "which Ascension level": 0 without Ascension. */
    public static final String ASCENSION = "ascension";

    /** The Player Setup choice of a character. */
    public static final String CHARACTER = "character";

    private static final ScorePad PAD = ScorePad.cooperative(
            1,
            4,
            // No Expansions.
            List.of(),
            List.of(
                    new Variant.Choice(LAST_ACT, List.of("actI", "actII", "actIII", "actIV")).byDefault("actIII"),
                    new Variant.Range(ASCENSION, 0, 13)),
            // No points: the party wins or loses.
            List.of(),
            List.of(PlayerSetupChoice.of(CHARACTER, List.of("ironclad", "silent", "defect", "watcher"))
                    .eachOptionOncePerPlay()
                    .inAlphabeticalOrder()),
            RecordingMode.WINNER_ONLY);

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
