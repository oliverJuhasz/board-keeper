package io.github.oliverjuhasz.boardkeeper.plays;

import static io.github.oliverjuhasz.boardkeeper.plays.PlayRequests.calicoPad;
import static io.github.oliverjuhasz.boardkeeper.plays.PlayRequests.idOf;
import static io.github.oliverjuhasz.boardkeeper.plays.PlayRequests.pointsPlay;
import static io.github.oliverjuhasz.boardkeeper.plays.PlayRequests.scored;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.oliverjuhasz.boardkeeper.AgentTest;
import io.github.oliverjuhasz.boardkeeper.TestAgent;
import io.github.oliverjuhasz.boardkeeper.TestBrowser;
import io.github.oliverjuhasz.boardkeeper.TestDatabase;
import io.github.oliverjuhasz.boardkeeper.access.Permission;
import io.github.oliverjuhasz.boardkeeper.accounts.internal.TestAccounts;
import io.github.oliverjuhasz.boardkeeper.gameapi.RecordingMode;
import io.github.oliverjuhasz.boardkeeper.games.Game.RecordingDefaults;
import io.github.oliverjuhasz.boardkeeper.games.Games;
import io.github.oliverjuhasz.boardkeeper.players.Players;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import tools.jackson.databind.JsonNode;

/** The MCP tools about the Plays: the play history and a single Play (ADR 0025). */
@AgentTest
class PlayToolsTests {

    @LocalServerPort
    private int port;

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private TestDatabase database;

    @Autowired
    private TestAccounts accounts;

    @Autowired
    private Games games;

    @Autowired
    private Players players;

    private UUID azul;
    private UUID calico;
    private UUID anna;
    private UUID dora;
    private String calicoPlay;
    private String azulPlay;

    /** An Admin recorded a Play of Calico and, a day later, one of Azul, through the API. */
    @BeforeEach
    void startWithTwoPlays() {
        database.empty();
        games.addGamesOfModules();
        accounts.admin("recorder");
        TestBrowser recorder = accounts.signedIn(mvc, "recorder");
        azul = games.create("Azul", new RecordingDefaults(false, RecordingMode.POINTS, false))
                .id();
        calico = games.findByName("Calico").orElseThrow().id();
        anna = players.create("Anna").id();
        dora = players.create("Dora").id();
        calicoPlay = idOf(recorder.post(
                "/api/plays",
                pointsPlay(calico, "2026-03-14", calicoPad(anna, 28, 23, 21), calicoPad(dora, 21, 19, 18))));
        azulPlay = idOf(recorder.post("/api/plays", pointsPlay(azul, "2026-03-15", scored(anna, 40), scored(dora, 55))));
    }

    @Test
    void thePlayHistoryIsNewestFirstWithTheNamesOfItsGamesAndKeys() {
        try (TestAgent agent = memberAgent()) {
            JsonNode answer = agent.answer("play_history");

            assertThat(ids(answer.get("plays"))).containsExactly(azulPlay, calicoPlay);
            assertThat(answer.has("next")).isFalse();
            JsonNode names = answer.get("names");
            assertThat(names.get(azul.toString()).asString()).isEqualTo("Azul");
            assertThat(names.get(calico.toString()).asString()).isEqualTo("Calico");
            assertThat(names.get("calico.category.cats").asString()).isEqualTo("Cats");
        }
    }

    @Test
    void thePlayHistoryCanBeNarrowedAndPaged() {
        try (TestAgent agent = memberAgent()) {
            JsonNode ofCalico = agent.answer("play_history", Map.of("gameId", calico.toString()));
            assertThat(ids(ofCalico.get("plays"))).containsExactly(calicoPlay);

            JsonNode firstPage = agent.answer("play_history", Map.of("limit", 1));
            assertThat(ids(firstPage.get("plays"))).containsExactly(azulPlay);

            JsonNode secondPage = agent.answer(
                    "play_history", Map.of("limit", 1, "after", firstPage.get("next").asString()));
            assertThat(ids(secondPage.get("plays"))).containsExactly(calicoPlay);

            JsonNode onTheDay = agent.answer("play_history", Map.of("from", "2026-03-15", "to", "2026-03-15"));
            assertThat(ids(onTheDay.get("plays"))).containsExactly(azulPlay);

            JsonNode withAnna = agent.answer("play_history", Map.of("playerIds", List.of(anna.toString())));
            assertThat(ids(withAnna.get("plays"))).containsExactly(azulPlay, calicoPlay);
        }
    }

    @Test
    void aPlayIsShownWithItsResultsAndWhetherTheAccountMayChangeIt() {
        try (TestAgent agent = memberAgent()) {
            JsonNode answer = agent.answer("show_play", Map.of("playId", calicoPlay));

            JsonNode play = answer.get("play");
            assertThat(play.get("game").get("id").asString()).isEqualTo(calico.toString());
            JsonNode annasResult = play.get("results").get(0);
            assertThat(annasResult.get("player").get("name").asString()).isEqualTo("Anna");
            assertThat(annasResult.get("scores").get("cats").asInt()).isEqualTo(23);
            assertThat(annasResult.get("total").asInt()).isEqualTo(72);
            assertThat(annasResult.get("placing").asInt()).isEqualTo(1);
            // The Member neither recorded it nor took part in it.
            assertThat(play.get("canChange").asBoolean()).isFalse();
            assertThat(answer.get("names").get("calico.category.buttons").asString()).isEqualTo("Buttons");
        }
    }

    @Test
    void aPlayThatDoesNotExistIsRefusedWithTheApisCode() {
        try (TestAgent agent = memberAgent()) {
            JsonNode refusal = agent.refusal("show_play", Map.of("playId", UUID.randomUUID().toString()));

            assertThat(refusal.get("status").asInt()).isEqualTo(404);
            assertThat(refusal.get("code").asString()).isEqualTo("plays.notFound");
        }
    }

    @Test
    void aMalformedPageIsRefusedWithTheApisCode() {
        try (TestAgent agent = memberAgent()) {
            JsonNode refusal = agent.refusal("play_history", Map.of("after", "not-a-page"));

            assertThat(refusal.get("status").asInt()).isEqualTo(400);
            assertThat(refusal.get("code").asString()).isEqualTo("request.invalid");
        }
    }

    /** An agent with the API Key of a Member who may use API Keys. */
    private TestAgent memberAgent() {
        accounts.memberWith("member", Permission.USE_API_KEYS);
        return TestAgent.connect(port, accounts.apiKey("member"));
    }

    private static List<String> ids(JsonNode plays) {
        List<String> ids = new ArrayList<>();
        plays.forEach(play -> ids.add(play.get("id").asString()));
        return ids;
    }
}
