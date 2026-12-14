package io.github.oliverjuhasz.boardkeeper.gamemodules.cavernacavevscave;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import io.github.oliverjuhasz.boardkeeper.gameapi.Expansion;
import io.github.oliverjuhasz.boardkeeper.gameapi.GameModule;
import io.github.oliverjuhasz.boardkeeper.gameapi.InvalidPlayException;
import io.github.oliverjuhasz.boardkeeper.gameapi.Outcome;
import io.github.oliverjuhasz.boardkeeper.gameapi.PlayEntry;
import io.github.oliverjuhasz.boardkeeper.gameapi.PlayerEntry;
import io.github.oliverjuhasz.boardkeeper.gameapi.PlayerResult;
import io.github.oliverjuhasz.boardkeeper.gameapi.RecordingMode;
import io.github.oliverjuhasz.boardkeeper.gameapi.ScoreCategory;
import io.github.oliverjuhasz.boardkeeper.gameapi.Variant;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.ServiceLoader;
import org.junit.jupiter.api.Test;

class CavernaCaveVsCaveGameModuleTests {

    private static final Map<String, String> ERA_I = Map.of();
    private static final Map<String, String> BOTH_ERAS = Map.of("eraII", "true", "eraI", "played");
    private static final Map<String, String> QUICK_START = Map.of("eraII", "true", "eraI", "quickStart");
    private static final Map<String, String> SHORT_GAME = Map.of("eraII", "true", "eraI", "shortGame");

    private final CavernaCaveVsCaveGameModule module = new CavernaCaveVsCaveGameModule();

    @Test
    void isFoundThroughTheServiceLoader() {
        assertThat(ServiceLoader.load(GameModule.class))
                .extracting(GameModule::id)
                .contains(CavernaCaveVsCaveGameModule.ID);
    }

    /** Era I of the example on page 9 of the rulebook: Alice has 39 and 17, Bob 57 and 3. */
    @Test
    void eraIAddsUpTheRoomsAndTheGoldAsInTheRulebooksExample() {
        assertThat(results(ERA_I, eraI(39, 17), eraI(57, 3)))
                .containsExactly(new PlayerResult(56, 2, false), new PlayerResult(60, 1, true));
    }

    /**
     * The whole example on page 9: era II scores Alice 100 for her rooms, 19 for weapons and 4
     * for gold, and Bob 112, 5, and 1 for iron. Era I's scores are added: 179 to 178.
     */
    @Test
    void eraIIIsAddedToEraIAsInTheRulebooksExample() {
        assertThat(results(BOTH_ERAS, bothEras(39, 17, 100, 19, 4), bothEras(57, 3, 112, 5, 1)))
                .containsExactly(new PlayerResult(179, 1, true), new PlayerResult(178, 2, false));
    }

    /** Era I's rows hold their default, era I played, without asking, so era II's are added to them. */
    @Test
    void eraIIIsPlayedAfterEraIUnlessSaidOtherwise() {
        Map<String, String> withEraII = Map.of("eraII", "true");

        assertThat(module.scorePad().categoriesFor(withEraII, false))
                .extracting(ScoreCategory::key)
                .containsExactly("roomsEraI", "goldEraI", "roomsEraII", "weapons", "ironAndGold");
        assertThat(results(withEraII, bothEras(39, 17, 100, 19, 4), bothEras(57, 3, 112, 5, 1)))
                .extracting(PlayerResult::total)
                .containsExactly(179, 178);
    }

    /** The Quick Start and Short Game variants: "Your era II score is your final score." */
    @Test
    void withoutEraIOnlyEraIIIsScored() {
        for (Map<String, String> setup : List.of(QUICK_START, SHORT_GAME)) {
            assertThat(module.scorePad().categoriesFor(setup, false))
                    .extracting(ScoreCategory::key)
                    .containsExactly("roomsEraII", "weapons", "ironAndGold");
            assertThat(results(setup, eraII(100, 19, 4), eraII(112, 5, 1)))
                    .containsExactly(new PlayerResult(123, 1, true), new PlayerResult(118, 2, false));
            // The upper part of the pad is left empty.
            assertRefused("notRecorded", entry(setup, bothEras(39, 17, 100, 19, 4), eraII(112, 5, 1)));
        }
        assertRefused("scoreMissing", entry(BOTH_ERAS, eraII(100, 19, 4), eraII(112, 5, 1)));
    }

    /** How era I was played is a question only with era II, and era II's rows come only with it. */
    @Test
    void eraIIIsAnExpansion() {
        assertThat(module.scorePad().expansions()).extracting(Expansion::key).containsExactly("eraII");
        assertThat(module.scorePad().variantsFor(ERA_I, false)).isEmpty();
        assertThat(module.scorePad().variantsFor(BOTH_ERAS, false)).extracting(Variant::key).containsExactly("eraI");
        assertRefused("notRecorded", entry(Map.of("eraI", "shortGame"), eraI(39, 17), eraI(57, 3)));
        assertRefused("notRecorded", entry(ERA_I, bothEras(39, 17, 100, 19, 4), bothEras(57, 3, 112, 5, 1)));
    }

    /**
     * The rooms decide a tie, and they are not on the pad. With era II, so does a half point for
     * iron and gold that the pad rounded down: the recorder is asked either way.
     */
    @Test
    void aTieForFirstPlaceIsLeftToTheRecorder() {
        Outcome.Competitive tied = score(ERA_I, eraI(50, 6), eraI(46, 10));

        assertThat(tied.results()).extracting(PlayerResult::placing).containsExactly(1, 1);
        assertThat(tied.tieForRecorder()).containsExactly(0, 1);

        // Alice has 3 iron and Bob 2: 1½ points against 1, both entered as 1. Alice's half point
        // wins her the tie, which the recorder says.
        Outcome.Competitive halfAPoint =
                score(BOTH_ERAS, winnerOfTheTie(bothEras(39, 17, 100, 19, 1)), bothEras(57, 3, 112, 3, 1));
        assertThat(halfAPoint.tieForRecorder()).containsExactly(0, 1);
        assertThat(halfAPoint.results())
                .containsExactly(new PlayerResult(176, 1, true), new PlayerResult(176, 2, false));
    }

    @Test
    void theGoodsTrackLimitsGoldWeaponsAndIron() {
        assertThat(results(BOTH_ERAS, bothEras(30, 19, 80, 19, 14), bothEras(30, 0, 80, 0, 0)))
                .extracting(PlayerResult::total)
                .containsExactly(30 + 19 + 80 + 19 + 14, 110);
        assertRefused("scoreNotAllowed", entry(ERA_I, eraI(39, 20), eraI(57, 3)));
        assertRefused("scoreNotAllowed", entry(BOTH_ERAS, bothEras(39, 17, 100, 20, 4), bothEras(57, 3, 112, 5, 1)));
        assertRefused("scoreNotAllowed", entry(BOTH_ERAS, bothEras(39, 17, 100, 19, 15), bothEras(57, 3, 112, 5, 1)));
        assertRefused("scoreNotAllowed", entry(ERA_I, eraI(-1, 17), eraI(57, 3)));
    }

    @Test
    void isRecordedForOneOrTwoPlayers() {
        assertRefused("tooFewPlayers", entry(ERA_I));
        assertRefused("tooManyPlayers", entry(ERA_I, eraI(39, 17), eraI(57, 3), eraI(40, 2)));
    }

    /** The solo game's goal, at least 50 or more than 180, can be read from the score: nobody wins. */
    @Test
    void aSoloPlayIsRecordedForScoreOnly() {
        assertThat(results(ERA_I, eraI(45, 7))).containsExactly(new PlayerResult(52, null, null));
        assertThat(results(BOTH_ERAS, bothEras(45, 7, 98, 12, 9))).containsExactly(new PlayerResult(171, null, null));
    }

    @Test
    void canBeRecordedWithOnlyTheWinner() {
        PlayEntry entry = new PlayEntry(
                RecordingMode.WINNER_ONLY,
                BOTH_ERAS,
                List.of(new PlayerEntry(Map.of(), false), new PlayerEntry(Map.of(), true)),
                null);

        assertThat(((Outcome.Competitive) module.score(entry)).results())
                .containsExactly(new PlayerResult(null, null, false), new PlayerResult(null, null, true));
    }

    /** Everything the pad names has a text in English, and Dutch and Hungarian have the same texts. */
    @Test
    void hasATextForEverythingOnItsPadInEveryLanguage() throws Exception {
        String key = CavernaCaveVsCaveGameModule.KEY;
        Properties english = texts("en");
        assertThat(english).containsKeys(key + ".name", key + ".tie");
        for (Expansion expansion : module.scorePad().expansions()) {
            assertThat(english).containsKey(key + ".expansion." + expansion.key());
        }
        for (Variant variant : module.scorePad().variants()) {
            assertThat(english).containsKey(key + ".variant." + variant.key());
            for (String option : ((Variant.Choice) variant).options()) {
                assertThat(english).containsKey(key + ".variant." + variant.key() + "." + option);
            }
        }
        for (ScoreCategory category : module.scorePad().categories()) {
            assertThat(english).containsKey(key + ".category." + category.key());
        }
        assertThat(texts("nl").keySet()).isEqualTo(english.keySet());
        assertThat(texts("hu").keySet()).isEqualTo(english.keySet());
    }

    private Properties texts(String language) throws Exception {
        Properties texts = new Properties();
        String file = "/i18n/" + CavernaCaveVsCaveGameModule.KEY + "_" + language + ".properties";
        try (var in = getClass().getResourceAsStream(file)) {
            texts.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        return texts;
    }

    private Outcome.Competitive score(Map<String, String> setup, PlayerEntry... players) {
        return (Outcome.Competitive) module.score(entry(setup, players));
    }

    private List<PlayerResult> results(Map<String, String> setup, PlayerEntry... players) {
        return score(setup, players).results();
    }

    private void assertRefused(String reason, PlayEntry entry) {
        assertThatExceptionOfType(InvalidPlayException.class)
                .isThrownBy(() -> module.score(entry))
                .extracting(InvalidPlayException::reason)
                .isEqualTo(reason);
    }

    private static PlayEntry entry(Map<String, String> setup, PlayerEntry... players) {
        return new PlayEntry(RecordingMode.POINTS, setup, Arrays.asList(players), null);
    }

    /** A Player's pad after era I alone. */
    private static PlayerEntry eraI(int rooms, int gold) {
        return new PlayerEntry(Map.of("roomsEraI", rooms, "goldEraI", gold), false);
    }

    /** A Player's pad after era II alone, in the Quick Start or Short Game variant. */
    private static PlayerEntry eraII(int rooms, int weapons, int ironAndGold) {
        return new PlayerEntry(Map.of("roomsEraII", rooms, "weapons", weapons, "ironAndGold", ironAndGold), false);
    }

    /** A Player's pad after both eras. */
    private static PlayerEntry bothEras(int roomsEraI, int goldEraI, int roomsEraII, int weapons, int ironAndGold) {
        Map<String, Integer> rows = new HashMap<>(eraI(roomsEraI, goldEraI).scores());
        rows.putAll(eraII(roomsEraII, weapons, ironAndGold).scores());
        return new PlayerEntry(rows, false);
    }

    private static PlayerEntry winnerOfTheTie(PlayerEntry player) {
        return new PlayerEntry(player.scores(), true);
    }
}
