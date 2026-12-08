package io.github.oliverjuhasz.boardkeeper.gamemodules.santorini;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import io.github.oliverjuhasz.boardkeeper.gameapi.Expansion;
import io.github.oliverjuhasz.boardkeeper.gameapi.GameModule;
import io.github.oliverjuhasz.boardkeeper.gameapi.InvalidPlayException;
import io.github.oliverjuhasz.boardkeeper.gameapi.Outcome;
import io.github.oliverjuhasz.boardkeeper.gameapi.PlayEntry;
import io.github.oliverjuhasz.boardkeeper.gameapi.PlayerEntry;
import io.github.oliverjuhasz.boardkeeper.gameapi.PlayerResult;
import io.github.oliverjuhasz.boardkeeper.gameapi.PlayerSetupChoice;
import io.github.oliverjuhasz.boardkeeper.gameapi.RecordingMode;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.ServiceLoader;
import org.junit.jupiter.api.Test;

class SantoriniGameModuleTests {

    private static final Map<String, String> BASE_GAME = Map.of();
    private static final Map<String, String> WITH_GOLDEN_FLEECE = Map.of("goldenFleece", Expansion.WITH);

    private final SantoriniGameModule module = new SantoriniGameModule();

    @Test
    void isFoundThroughTheServiceLoader() {
        assertThat(ServiceLoader.load(GameModule.class)).extracting(GameModule::id).contains(SantoriniGameModule.ID);
    }

    /** Page 1, "Winning the Game": a Play is won by a move, not on points. */
    @Test
    void hasNoPoints() {
        assertThat(module.scorePad().hasPoints()).isFalse();
        assertThat(module.scorePad().usualRecordingMode()).isEqualTo(RecordingMode.WINNER_ONLY);
        assertRefused("noPoints", new PlayEntry(RecordingMode.POINTS, BASE_GAME, Arrays.asList(lost(), lost()), null));
    }

    /** Page 1: "If one of your Workers moves up on top of level 3 during your turn, you instantly win!" */
    @Test
    void recordsWhoWonATwoPlayerPlay() {
        assertThat(module.score(play(BASE_GAME, lost(), won())))
                .isEqualTo(new Outcome.Competitive(
                        List.of(new PlayerResult(null, null, false), new PlayerResult(null, null, true)), List.of()));
        assertRefused("winnerMissing", play(BASE_GAME, lost(), lost()));
    }

    /** Page 6, "3 Players": "If only one player remains, they are the winner." */
    @Test
    void recordsWhoWonAThreePlayerPlay() {
        assertThat(module.score(play(BASE_GAME, won(), lost(), lost())))
                .isInstanceOfSatisfying(Outcome.Competitive.class, outcome -> assertThat(outcome.results())
                        .extracting(PlayerResult::won)
                        .containsExactly(true, false, false));
    }

    /** Pages 1 and 6: whoever wins does so "instantly", so a win is never shared. */
    @Test
    void hasOneWinner() {
        assertRefused("oneWinnerOnly", play(BASE_GAME, won(), won()));
        assertRefused("oneWinnerOnly", play(WITH_GOLDEN_FLEECE, won(), lost(), won()));
    }

    /** Page 6: the 4-player game is played in teams, which Board Keeper doesn't have. */
    @Test
    void isForTwoOrThreePlayers() {
        assertRefused("tooFewPlayers", play(BASE_GAME, won()));
        assertRefused("tooManyPlayers", play(BASE_GAME, won(), lost(), lost(), lost()));
        assertRefused("tooManyPlayers", play(WITH_GOLDEN_FLEECE, won(), lost(), lost(), lost()));
    }

    /** Page 2: the Challenger "chooses God Powers equal to the number of players", one card each. */
    @Test
    void givesEachPlayerAGodPowerOfTheirOwn() {
        assertThat(module.score(play(BASE_GAME, won("apollo"), lost("zeus"), lost()))).isNotNull();
        assertRefused("chosenTwice", play(BASE_GAME, won("apollo"), lost("apollo")));
        assertRefused("notRecorded", play(BASE_GAME, won("cerberus"), lost()));
    }

    /** Pages 2 and 3: the thirty God Powers of the box, in the order of their numbers. */
    @Test
    void offersTheGodPowersOfTheBox() {
        PlayerSetupChoice godPower = module.scorePad().playerSetup().getFirst();

        assertThat(godPower.key()).isEqualTo("godPower");
        // Offered by name, in each language, but listed here in the order of the cards' numbers.
        assertThat(godPower.alphabetical()).isTrue();
        assertThat(godPower.optionsFor(module.scorePad(), BASE_GAME))
                .hasSize(30)
                .startsWith("apollo", "artemis", "athena")
                .endsWith("selene", "triton", "zeus");
    }

    /**
     * Pages 4 and 5: Golden Fleece's fifteen Gods and ten Heroes come after them, and only with the
     * expansion. A Hero is played instead of a God Power, so it is an option of the same choice.
     */
    @Test
    void offersTheGodsAndHeroesOfGoldenFleeceOnlyWithIt() {
        PlayerSetupChoice godPower = module.scorePad().playerSetup().getFirst();

        assertThat(godPower.optionsFor(module.scorePad(), WITH_GOLDEN_FLEECE))
                .hasSize(55)
                .containsSubsequence("zeus", "aeolus", "urania", "achilles", "theseus");
        assertThat(module.score(play(WITH_GOLDEN_FLEECE, won("medea"), lost("aeolus")))).isNotNull();
        assertRefused("needsExpansion", play(BASE_GAME, won("medea"), lost("aeolus")));
        assertRefused("needsExpansion", play(BASE_GAME, won("apollo"), lost("tartarus")));
    }

    /** Everything the pad names has a text in English, and Dutch and Hungarian have the same texts. */
    @Test
    void hasATextForEverythingOnItsPadInEveryLanguage() throws Exception {
        String prefix = SantoriniGameModule.KEY + ".";
        Properties english = texts("en");
        assertThat(english).containsKeys(prefix + "name", prefix + "expansion.goldenFleece");
        for (PlayerSetupChoice choice : module.scorePad().playerSetup()) {
            assertThat(english).containsKey(prefix + "playerSetup." + choice.key());
            for (String option : choice.options()) {
                assertThat(english).containsKey(prefix + "playerSetup." + choice.key() + "." + option);
            }
        }
        assertThat(texts("nl").keySet()).isEqualTo(english.keySet());
        assertThat(texts("hu").keySet()).isEqualTo(english.keySet());
    }

    private Properties texts(String language) throws Exception {
        Properties texts = new Properties();
        try (var file = getClass().getResourceAsStream("/i18n/santorini_" + language + ".properties")) {
            texts.load(new InputStreamReader(file, StandardCharsets.UTF_8));
        }
        return texts;
    }

    private void assertRefused(String reason, PlayEntry entry) {
        assertThatExceptionOfType(InvalidPlayException.class)
                .isThrownBy(() -> module.score(entry))
                .extracting(InvalidPlayException::reason)
                .isEqualTo(reason);
    }

    /** A Play recorded, as every Play of Santorini is, with only its winner. */
    private static PlayEntry play(Map<String, String> setup, PlayerEntry... players) {
        return new PlayEntry(RecordingMode.WINNER_ONLY, setup, Arrays.asList(players), null);
    }

    /** The winner, playing without a God Power. */
    private static PlayerEntry won() {
        return new PlayerEntry(Map.of(), true);
    }

    private static PlayerEntry won(String godPower) {
        return new PlayerEntry(Map.of(), true, Map.of("godPower", godPower));
    }

    /** A Player who didn't win, playing without a God Power. */
    private static PlayerEntry lost() {
        return new PlayerEntry(Map.of(), false);
    }

    private static PlayerEntry lost(String godPower) {
        return new PlayerEntry(Map.of(), false, Map.of("godPower", godPower));
    }
}
