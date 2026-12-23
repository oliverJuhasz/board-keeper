package io.github.oliverjuhasz.boardkeeper.rulebooks;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.oliverjuhasz.boardkeeper.TestBrowser;
import io.github.oliverjuhasz.boardkeeper.TestDatabase;
import io.github.oliverjuhasz.boardkeeper.TestcontainersConfiguration;
import io.github.oliverjuhasz.boardkeeper.accounts.internal.TestAccounts;
import io.github.oliverjuhasz.boardkeeper.gameapi.RecordingMode;
import io.github.oliverjuhasz.boardkeeper.games.Game.RecordingDefaults;
import io.github.oliverjuhasz.boardkeeper.games.Games;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/** Reading and searching Rulebooks: the made-up ones in {@code src/test/resources/content}. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class RulebooksApiTests {

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private TestDatabase database;

    @Autowired
    private TestAccounts accounts;

    @Autowired
    private Games games;

    private TestBrowser member;
    private String calico;

    @BeforeEach
    void signInAsAMember() {
        database.empty();
        games.addGamesOfModules();
        accounts.member("bence");
        member = accounts.signedIn(mvc, "bence");
        calico = "/api/games/" + games.findByName("Calico").orElseThrow().id();
    }

    @Test
    void listsAGamesRulebooksByTitle() {
        assertThat(member.get(calico + "/rulebooks"))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo("""
                        [{"key": "complete-rules", "title": "Complete rules"},
                         {"key": "first-game", "title": "First game"}]
                        """);
        assertThat(member.get(calico + "/rulebooks"))
                .bodyJson()
                .extractingPath("$[0].characters")
                .asNumber()
                .satisfies(characters -> assertThat(characters.intValue()).isGreaterThan(500));
    }

    @Test
    void listsWhichGamesHaveRulebooks() {
        games.create("Azul", new RecordingDefaults(false, RecordingMode.POINTS, false));

        assertThat(member.get("/api/rulebooks"))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo("""
                        [{"gameId": "%s",
                          "rulebooks": [{"key": "complete-rules", "title": "Complete rules"},
                                        {"key": "first-game", "title": "First game"}]}]
                        """.formatted(games.findByName("Calico").orElseThrow().id()));
    }

    @Test
    void aGameWithoutRulebooksHasAnEmptyList() {
        UUID harmonies = games.findByName("Harmonies").orElseThrow().id();
        UUID azul = games.create("Azul", new RecordingDefaults(false, RecordingMode.POINTS, false))
                .id();

        assertThat(member.get("/api/games/" + harmonies + "/rulebooks")).hasStatusOk().bodyJson().isStrictlyEqualTo("[]");
        assertThat(member.get("/api/games/" + azul + "/rulebooks")).hasStatusOk().bodyJson().isStrictlyEqualTo("[]");
        assertThat(member.get("/api/games/" + azul + "/rulebook-search?words=resign"))
                .hasStatusOk()
                .bodyJson()
                .isStrictlyEqualTo("[]");
    }

    @Test
    void aRulebookComesWholeWithItsContents() {
        assertThat(member.get(calico + "/rulebooks/complete-rules"))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo("""
                        {"key": "complete-rules", "title": "Complete rules",
                         "sections": [
                           {"key": "calico--complete-rules", "level": 1, "heading": "Calico — Complete rules"},
                           {"key": "contents", "level": 2, "heading": "Contents", "page": "1"},
                           {"key": "setting-up", "level": 2, "heading": "Setting up", "page": "1"},
                           {"key": "your-turn", "level": 2, "heading": "Your turn", "page": "1"},
                           {"key": "sewing", "level": 3, "heading": "Sewing", "page": "2"},
                           {"key": "leaving-the-table", "level": 3, "heading": "Leaving the table", "page": "2"},
                           {"key": "the-end", "level": 2, "heading": "The end", "page": "3"},
                           {"key": "sewing-1", "level": 3, "heading": "Sewing", "page": "3"}]}
                        """);
        assertThat(member.get(calico + "/rulebooks/complete-rules"))
                .bodyJson()
                .extractingPath("$.text")
                .asString()
                .startsWith("# Calico — Complete rules\n")
                .endsWith("count double.\n");
    }

    @Test
    void aSectionComesWithWhatIsUnderIt() {
        assertThat(member.get(calico + "/rulebooks/complete-rules/sections/sewing-1"))
                .hasStatusOk()
                .bodyJson()
                .isStrictlyEqualTo("""
                        {"rulebook": "complete-rules", "title": "Complete rules",
                         "section": {"key": "sewing-1", "level": 3, "heading": "Sewing", "page": "3"},
                         "above": ["The end"],
                         "text": "### Sewing\\n\\nPatches sewn in the last round count double."}
                        """);
    }

    @Test
    void searchingAnswersForEachRulebookApart() {
        assertThat(member.get(calico + "/rulebook-search?words=can I resign?"))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo("""
                        [{"key": "complete-rules", "title": "Complete rules",
                          "passages": [{"section": "leaving-the-table", "heading": "Leaving the table",
                                        "above": ["Your turn"], "page": "2"}]},
                         {"key": "first-game", "title": "First game",
                          "passages": [{"section": "when-it-goes-badly", "above": []}]}]
                        """);
    }

    @Test
    void whatDoesNotExistIsNotFound() {
        assertThat(member.get("/api/games/" + UUID.randomUUID() + "/rulebooks"))
                .hasStatus(HttpStatus.NOT_FOUND)
                .bodyJson()
                .extractingPath("$.code")
                .isEqualTo("games.notFound");
        assertThat(member.get(calico + "/rulebooks/solo"))
                .hasStatus(HttpStatus.NOT_FOUND)
                .bodyJson()
                .extractingPath("$.code")
                .isEqualTo("rulebooks.notFound");
        assertThat(member.get(calico + "/rulebooks/first-game/sections/solo"))
                .hasStatus(HttpStatus.NOT_FOUND)
                .bodyJson()
                .extractingPath("$.code")
                .isEqualTo("rulebooks.sectionNotFound");
    }

    @Test
    void nobodyReadsARulebookWithoutSigningIn() {
        for (String address : new String[] {
            "/rulebooks", "/rulebooks/first-game", "/rulebooks/first-game/sections/contents", "/rulebook-search?words=x"
        }) {
            assertThat(mvc.get().uri(calico + address)).hasStatus(HttpStatus.UNAUTHORIZED);
        }
        assertThat(mvc.get().uri("/api/rulebooks")).hasStatus(HttpStatus.UNAUTHORIZED);
    }
}
