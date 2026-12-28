package io.github.oliverjuhasz.boardkeeper.stats;

import static io.github.oliverjuhasz.boardkeeper.plays.PlayRequests.calicoPad;
import static io.github.oliverjuhasz.boardkeeper.plays.PlayRequests.pointsPlay;
import static io.github.oliverjuhasz.boardkeeper.plays.PlayRequests.scored;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import io.github.oliverjuhasz.boardkeeper.AgentTest;
import io.github.oliverjuhasz.boardkeeper.TestAgent;
import io.github.oliverjuhasz.boardkeeper.TestBrowser;
import io.github.oliverjuhasz.boardkeeper.TestDatabase;
import io.github.oliverjuhasz.boardkeeper.accounts.internal.TestAccounts;
import io.github.oliverjuhasz.boardkeeper.gameapi.RecordingMode;
import io.github.oliverjuhasz.boardkeeper.games.Game.RecordingDefaults;
import io.github.oliverjuhasz.boardkeeper.games.Games;
import io.github.oliverjuhasz.boardkeeper.players.Players;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import tools.jackson.databind.JsonNode;

/**
 * The MCP tools about statistics (ADR 0025). The statistics catch up with a Play a moment after it
 * is recorded, so every test waits for its numbers to arrive.
 */
@AgentTest
class StatsToolsTests {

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

    /** Anna and Dora played Calico once and Azul once, and each won one. */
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
        recorder.post(
                "/api/plays",
                pointsPlay(calico, "2026-03-14", calicoPad(anna, 28, 23, 21), calicoPad(dora, 21, 19, 18)));
        recorder.post("/api/plays", pointsPlay(azul, "2026-03-15", scored(anna, 40), scored(dora, 55)));
    }

    @Test
    void aGamesStatisticsComeWithTheNamesOfItsKeys() {
        try (TestAgent agent = TestAgent.connect(port, accounts.apiKey("recorder"))) {
            JsonNode answer = eventually(() -> {
                JsonNode statistics = agent.answer("game_statistics", Map.of("gameId", calico.toString()));
                assertThat(statistics.get("statistics").get("plays").asInt()).isEqualTo(1);
                return statistics;
            });

            JsonNode annas = answer.get("statistics").get("players").get(0);
            assertThat(annas.get("name").asString()).isEqualTo("Anna");
            assertThat(annas.get("wins").asInt()).isEqualTo(1);
            assertThat(answer.get("statistics").get("categoryAverages").get("cats").asDouble())
                    .isEqualTo(21.0);
            assertThat(answer.get("names").get("calico.category.cats").asString()).isEqualTo("Cats");
            assertThat(answer.get("names").get(calico.toString()).asString()).isEqualTo("Calico");
        }
    }

    @Test
    void aPlayersStatisticsNameEachGame() {
        try (TestAgent agent = TestAgent.connect(port, accounts.apiKey("recorder"))) {
            JsonNode answer = eventually(() -> {
                JsonNode statistics = agent.answer("player_statistics", Map.of("playerId", anna.toString()));
                assertThat(statistics.get("statistics").get("plays").asInt()).isEqualTo(2);
                return statistics;
            });

            assertThat(answer.get("statistics").get("againstOthers").get("wins").asInt())
                    .isEqualTo(1);
            assertThat(answer.get("statistics").get("games")).hasSize(2);
            assertThat(answer.get("names").get(azul.toString()).asString()).isEqualTo("Azul");
            assertThat(answer.get("names").get(calico.toString()).asString()).isEqualTo("Calico");
        }
    }

    @Test
    void aHeadToHeadRecordNamesEachGame() {
        try (TestAgent agent = TestAgent.connect(port, accounts.apiKey("recorder"))) {
            JsonNode answer = eventually(() -> {
                JsonNode found = agent.answer(
                        "head_to_head_record", Map.of("playerId", anna.toString(), "opponentId", dora.toString()));
                assertThat(found.get("record").get("plays").asInt()).isEqualTo(2);
                return found;
            });

            assertThat(answer.get("record").get("ahead").asInt()).isEqualTo(1);
            assertThat(answer.get("record").get("behind").asInt()).isEqualTo(1);
            assertThat(answer.get("record").get("games")).hasSize(2);
            assertThat(answer.get("names").get(azul.toString()).asString()).isEqualTo("Azul");
        }
    }

    @Test
    void aPlayerThatDoesNotExistIsRefusedWithTheApisCode() {
        try (TestAgent agent = TestAgent.connect(port, accounts.apiKey("recorder"))) {
            JsonNode refusal = agent.refusal("player_statistics", Map.of("playerId", UUID.randomUUID().toString()));

            assertThat(refusal.get("status").asInt()).isEqualTo(404);
            assertThat(refusal.get("code").asString()).isEqualTo("players.notFound");
        }
    }

    /** The answer once the assertions in it hold, which they do once the statistics have caught up. */
    private static JsonNode eventually(java.util.concurrent.Callable<JsonNode> answer) {
        return await().atMost(Duration.ofSeconds(10)).ignoreExceptions().until(answer, result -> true);
    }
}
