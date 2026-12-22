package io.github.oliverjuhasz.boardkeeper.gamemodules.slaythespire;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import io.github.oliverjuhasz.boardkeeper.gameapi.GameModule;
import io.github.oliverjuhasz.boardkeeper.gameapi.GroupEntry;
import io.github.oliverjuhasz.boardkeeper.gameapi.InvalidPlayException;
import io.github.oliverjuhasz.boardkeeper.gameapi.Outcome;
import io.github.oliverjuhasz.boardkeeper.gameapi.PlayEntry;
import io.github.oliverjuhasz.boardkeeper.gameapi.PlayerEntry;
import io.github.oliverjuhasz.boardkeeper.gameapi.PlayerSetupChoice;
import io.github.oliverjuhasz.boardkeeper.gameapi.RecordingMode;
import io.github.oliverjuhasz.boardkeeper.gameapi.Variant;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Map;
import java.util.Properties;
import java.util.ServiceLoader;
import org.junit.jupiter.api.Test;

class SlayTheSpireGameModuleTests {

    private final SlayTheSpireGameModule module = new SlayTheSpireGameModule();

    @Test
    void isFoundThroughTheServiceLoader() {
        assertThat(ServiceLoader.load(GameModule.class)).extracting(GameModule::id).contains(SlayTheSpireGameModule.ID);
    }

    /** Page 2: "If players defeat the final Boss, they win the game!", and a death loses it for the party. */
    @Test
    void thePartyWinsOrLosesTogether() {
        assertThat(module.score(play(Map.of(), true, character("ironclad"), character("silent"))))
                .isEqualTo(new Outcome.Cooperative(true, null));
        assertThat(module.score(play(Map.of(), false, character("ironclad"), character("silent"))))
                .isEqualTo(new Outcome.Cooperative(false, null));
    }

    @Test
    void hasNoPoints() {
        assertThat(module.scorePad().cooperative()).isTrue();
        assertThat(module.scorePad().hasPoints()).isFalse();
        assertRefused(
                "noPoints",
                new PlayEntry(
                        RecordingMode.POINTS, Map.of(), Arrays.asList(character("ironclad")), new GroupEntry(true, Map.of())));
    }

    /** Page 2: "You can stop playing at the end of any Act!", and a party can die in any of them. */
    @Test
    void aPlayCanEndInAnyActWonOrLost() {
        for (String act : new String[] {"actI", "actII", "actIII", "actIV"}) {
            for (boolean won : new boolean[] {true, false}) {
                assertThat(module.score(play(Map.of("lastAct", act), won, character("defect"))))
                        .isEqualTo(new Outcome.Cooperative(won, null));
            }
        }
        assertThat(module.scorePad().valueOf("lastAct", Map.of())).isEqualTo("actIII");
        assertRefused("notRecorded", play(Map.of("lastAct", "actV"), true, character("defect")));
    }

    /** Page 20: Ascension has thirteen levels, each with the modifiers of those before it. */
    @Test
    void ascensionGoesUpToThirteen() {
        assertThat(module.scorePad().valueOf("ascension", Map.of())).isEqualTo("0");
        for (String level : new String[] {"0", "1", "13"}) {
            assertThat(module.score(play(Map.of("ascension", level), true, character("watcher"))))
                    .isEqualTo(new Outcome.Cooperative(true, null));
        }
        assertRefused("notRecorded", play(Map.of("ascension", "14"), true, character("watcher")));
    }

    /** Page 4: "Each player chooses a character", and there is one of each, for one to four players. */
    @Test
    void isForOneToFourPlayersEachWithACharacterOfTheirOwn() {
        assertThat(module.score(play(Map.of(), true, character("ironclad"))))
                .isEqualTo(new Outcome.Cooperative(true, null));
        assertThat(module.score(play(
                        Map.of(), true, character("ironclad"), character("silent"), character("defect"), character("watcher"))))
                .isEqualTo(new Outcome.Cooperative(true, null));
        // A character nobody remembers can be left open.
        assertThat(module.score(play(Map.of(), true, anyCharacter(), anyCharacter())))
                .isEqualTo(new Outcome.Cooperative(true, null));
        assertRefused("tooFewPlayers", play(Map.of(), true));
        assertRefused(
                "tooManyPlayers",
                play(Map.of(), true, anyCharacter(), anyCharacter(), anyCharacter(), anyCharacter(), anyCharacter()));
        assertRefused("chosenTwice", play(Map.of(), true, character("silent"), character("silent")));
        assertThat(module.scorePad().playerSetup().getFirst().alphabetical()).isTrue();
    }

    /** Everything the pad names has a text in English, and Dutch and Hungarian have the same texts. */
    @Test
    void hasATextForEverythingOnItsPadInEveryLanguage() throws Exception {
        String prefix = SlayTheSpireGameModule.KEY + ".";
        Properties english = texts("en");
        assertThat(english).containsKeys(prefix + "name", prefix + "variant.ascension.0");
        for (Variant variant : module.scorePad().variants()) {
            assertThat(english).containsKey(prefix + "variant." + variant.key());
            if (variant instanceof Variant.Choice choice) {
                for (String option : choice.options()) {
                    assertThat(english).containsKey(prefix + "variant." + variant.key() + "." + option);
                }
            }
        }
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
        try (var file = getClass().getResourceAsStream("/i18n/slay-the-spire_" + language + ".properties")) {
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

    private static PlayEntry play(Map<String, String> setup, boolean won, PlayerEntry... players) {
        return new PlayEntry(RecordingMode.WINNER_ONLY, setup, Arrays.asList(players), new GroupEntry(won, Map.of()));
    }

    private static PlayerEntry character(String character) {
        return new PlayerEntry(Map.of(), false, Map.of("character", character));
    }

    private static PlayerEntry anyCharacter() {
        return new PlayerEntry(Map.of(), false);
    }
}
