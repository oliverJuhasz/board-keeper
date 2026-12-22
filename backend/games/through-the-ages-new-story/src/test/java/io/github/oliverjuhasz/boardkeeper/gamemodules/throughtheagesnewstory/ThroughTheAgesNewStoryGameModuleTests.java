package io.github.oliverjuhasz.boardkeeper.gamemodules.throughtheagesnewstory;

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
import io.github.oliverjuhasz.boardkeeper.gameapi.VictoryType;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.ServiceLoader;
import org.junit.jupiter.api.Test;

/** The rulebooks have no example of a whole final scoring, so the numbers here are made up. */
class ThroughTheAgesNewStoryGameModuleTests {

    private static final Map<String, String> BASE_GAME = Map.of();

    private final ThroughTheAgesNewStoryGameModule module = new ThroughTheAgesNewStoryGameModule();

    @Test
    void isFoundThroughTheServiceLoader() {
        assertThat(ServiceLoader.load(GameModule.class))
                .extracting(GameModule::id)
                .contains(ThroughTheAgesNewStoryGameModule.ID);
    }

    /** Page 1: the final scoring is added to the culture track, and the most culture points win. */
    @Test
    void theMostCulturePointsWinAfterTheFinalScoring() {
        // The final scoring turns it around: 148 + 61 is more than 160 + 45.
        assertThat(results(onPoints(BASE_GAME, culture(160, 45), culture(148, 61), culture(97, 30))))
                .containsExactly(
                        new PlayerResult(205, 2, false), new PlayerResult(209, 1, true), new PlayerResult(127, 3, false));
    }

    /** Page 1: "If there is a tie, the tied players share the victory." */
    @Test
    void aTieIsShared() {
        Outcome.Competitive outcome = score(onPoints(BASE_GAME, culture(150, 50), culture(160, 40), culture(100, 20)));

        assertThat(outcome.results())
                .containsExactly(
                        new PlayerResult(200, 1, true), new PlayerResult(200, 1, true), new PlayerResult(120, 3, false));
        assertThat(outcome.tieForRecorder()).isEmpty();
    }

    /** Page 11: "Science and culture points can never go below zero." */
    @Test
    void cultureIsNeverBelowZero() {
        assertThat(results(onPoints(BASE_GAME, culture(0, 0), culture(90, 30))))
                .extracting(PlayerResult::total)
                .containsExactly(0, 120);
        assertRefused("scoreNotAllowed", onPoints(BASE_GAME, culture(-1, 0), culture(90, 30)));
        assertRefused("scoreNotAllowed", onPoints(BASE_GAME, culture(80, -1), culture(90, 30)));
    }

    /** Page 4: "If there is only one player left in the game, the game ends and that player wins." */
    @Test
    void thePlayerLeftAfterEveryoneElseResignedWinsWithoutScores() {
        assertThat(results(resigned(true, false, false)))
                .containsExactly(
                        new PlayerResult(null, null, true),
                        new PlayerResult(null, null, false),
                        new PlayerResult(null, null, false));
        assertRefused("oneWinnerOnly", resigned(true, true, false));
        assertRefused(
                "notRecorded",
                new PlayEntry(
                        RecordingMode.POINTS,
                        BASE_GAME,
                        List.of(culture(90, 30), culture(80, 20)),
                        null,
                        "resignation"));
    }

    /** Page 4: "If there are still two or more players, they continue without you", and "You have lost." */
    @Test
    void aPlayerWhoResignedWhileOthersPlayedOnIsEnteredWithZero() {
        assertThat(results(onPoints(BASE_GAME, culture(120, 40), culture(0, 0), culture(130, 20))))
                .extracting(PlayerResult::placing)
                .containsExactly(1, 3, 2);
    }

    @Test
    void aPlaySaysHowItWasWon() {
        assertThat(module.scorePad().victoryTypesFor(BASE_GAME))
                .extracting(VictoryType::key)
                .containsExactly("culture", "resignation");
        assertRefused(
                "victoryTypeMissing",
                new PlayEntry(RecordingMode.POINTS, BASE_GAME, List.of(culture(90, 30), culture(80, 20)), null));
    }

    /** New Leaders and Wonders brings new cards, and is scored in the same way. */
    @Test
    void newLeadersAndWondersChangesNothingOnThePad() {
        Map<String, String> withExpansion = Map.of("newLeadersAndWonders", "true");

        assertThat(module.scorePad().categoriesFor(withExpansion, false))
                .isEqualTo(module.scorePad().categoriesFor(BASE_GAME, false))
                .extracting(ScoreCategory::key)
                .containsExactly("cultureTrack", "finalScoring");
        assertThat(results(onPoints(withExpansion, culture(160, 45), culture(148, 61))))
                .extracting(PlayerResult::total)
                .containsExactly(205, 209);
    }

    /**
     * Handbook, pages 21 and 24: the first game and the shorter game have a final scoring of their
     * own, which is added to the culture track all the same.
     */
    @Test
    void theShorterWaysToPlayAreScoredInTheSameRows() {
        assertThat(module.scorePad().valueOf("gameLength", BASE_GAME)).isEqualTo("fullGame");
        for (String length : List.of("fullGame", "shorterGame", "firstGame")) {
            Map<String, String> setup = Map.of("gameLength", length);
            assertThat(module.scorePad().categoriesFor(setup, false))
                    .extracting(ScoreCategory::key)
                    .containsExactly("cultureTrack", "finalScoring");
            assertThat(results(onPoints(setup, culture(70, 38), culture(64, 51))))
                    .containsExactly(new PlayerResult(108, 2, false), new PlayerResult(115, 1, true));
        }
        assertRefused("notRecorded", onPoints(Map.of("gameLength", "peacefulGame"), culture(70, 38), culture(64, 51)));
    }

    @Test
    void isForTwoToFourPlayers() {
        PlayerEntry anyone = culture(100, 20);

        assertRefused("tooFewPlayers", onPoints(BASE_GAME, anyone));
        assertThat(results(onPoints(BASE_GAME, anyone, anyone, anyone, anyone))).hasSize(4);
        assertRefused("tooManyPlayers", onPoints(BASE_GAME, anyone, anyone, anyone, anyone, anyone));
    }

    /** Everything the pad names has a text in English, and Dutch and Hungarian have the same texts. */
    @Test
    void hasATextForEverythingOnItsPadInEveryLanguage() throws Exception {
        String prefix = ThroughTheAgesNewStoryGameModule.KEY + ".";
        Properties english = texts("en");
        assertThat(english).containsKey(prefix + "name");
        for (Expansion expansion : module.scorePad().expansions()) {
            assertThat(english).containsKey(prefix + "expansion." + expansion.key());
        }
        for (Variant variant : module.scorePad().variants()) {
            assertThat(english).containsKey(prefix + "variant." + variant.key());
            for (String option : ((Variant.Choice) variant).options()) {
                assertThat(english).containsKey(prefix + "variant." + variant.key() + "." + option);
            }
        }
        for (ScoreCategory category : module.scorePad().categories()) {
            assertThat(english).containsKey(prefix + "category." + category.key());
        }
        for (VictoryType victoryType : module.scorePad().victoryTypes()) {
            assertThat(english).containsKey(prefix + "victoryType." + victoryType.key());
        }
        assertThat(texts("nl").keySet()).isEqualTo(english.keySet());
        assertThat(texts("hu").keySet()).isEqualTo(english.keySet());
    }

    private Properties texts(String language) throws Exception {
        Properties texts = new Properties();
        try (var file = getClass().getResourceAsStream("/i18n/through-the-ages-new-story_" + language + ".properties")) {
            texts.load(new InputStreamReader(file, StandardCharsets.UTF_8));
        }
        return texts;
    }

    private Outcome.Competitive score(PlayEntry entry) {
        return (Outcome.Competitive) module.score(entry);
    }

    private List<PlayerResult> results(PlayEntry entry) {
        return score(entry).results();
    }

    private void assertRefused(String reason, PlayEntry entry) {
        assertThatExceptionOfType(InvalidPlayException.class)
                .isThrownBy(() -> module.score(entry))
                .extracting(InvalidPlayException::reason)
                .isEqualTo(reason);
    }

    /** A Play played to the end, won on culture points. */
    private static PlayEntry onPoints(Map<String, String> setup, PlayerEntry... players) {
        return new PlayEntry(RecordingMode.POINTS, setup, Arrays.asList(players), null, "culture");
    }

    /** A Play of three that ended by resignation, with whether each of them won. */
    private static PlayEntry resigned(boolean first, boolean second, boolean third) {
        return new PlayEntry(
                RecordingMode.WINNER_ONLY,
                BASE_GAME,
                List.of(
                        new PlayerEntry(Map.of(), first),
                        new PlayerEntry(Map.of(), second),
                        new PlayerEntry(Map.of(), third)),
                null,
                "resignation");
    }

    private static PlayerEntry culture(int cultureTrack, int finalScoring) {
        return new PlayerEntry(Map.of("cultureTrack", cultureTrack, "finalScoring", finalScoring), false);
    }
}
