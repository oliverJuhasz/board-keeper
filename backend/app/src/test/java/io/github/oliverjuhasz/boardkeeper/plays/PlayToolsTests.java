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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** The MCP tools about the Plays: the play history and a single Play (ADR 0025). */
@AgentTest
class PlayToolsTests {

    private static final JsonMapper JSON = JsonMapper.builder().build();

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

    @Test
    void aPlayIsPreviewedThenRecorded() {
        Map<String, Object> play = azulInput("2026-03-20", scoredInput(anna, 40), scoredInput(dora, 55));

        try (TestAgent agent = memberAgent()) {
            JsonNode preview = agent.answer("preview_play", Map.of("play", play));
            JsonNode annasPreview = preview.get("preview").get("results").get(0);
            assertThat(annasPreview.get("total").asInt()).isEqualTo(40);
            assertThat(annasPreview.get("placing").asInt()).isEqualTo(2);
            assertThat(preview.get("preview").get("tieForRecorder")).isEmpty();
            assertThat(preview.get("names").get(anna.toString()).asString()).isEqualTo("Anna");

            JsonNode recorded = agent.answer("record_play", Map.of("play", play));
            JsonNode played = recorded.get("play");
            assertThat(played.get("playedOn").asString()).isEqualTo("2026-03-20");
            assertThat(played.get("recordedBy").get("name").asString()).isEqualTo("Player of member");
            assertThat(played.get("results").get(1).get("placing").asInt()).isEqualTo(1);
            assertThat(recorded.get("names").get(azul.toString()).asString()).isEqualTo("Azul");
        }
    }

    @Test
    void aTieTheScoresCannotDecideIsLeftToThePerson() {
        Map<String, Object> tied = calicoInput(calicoPadInput(anna, false), calicoPadInput(dora, false));

        try (TestAgent agent = memberAgent()) {
            JsonNode preview = agent.answer("preview_play", Map.of("play", tied));
            assertThat(ids(preview.get("preview").get("tieForRecorder")))
                    .containsExactlyInAnyOrder(anna.toString(), dora.toString());

            // The person said Dora won the tie.
            Map<String, Object> decided =
                    calicoInput(calicoPadInput(anna, false), calicoPadInput(dora, true));
            JsonNode results = agent.answer("record_play", Map.of("play", decided)).get("play").get("results");
            assertThat(results.get(0).get("placing").asInt()).isEqualTo(2);
            assertThat(results.get(1).get("placing").asInt()).isEqualTo(1);
        }
    }

    @Test
    void aPlayTheGameModuleRefusesComesWithItsReasonInWords() {
        try (TestAgent agent = memberAgent()) {
            JsonNode refusal =
                    agent.refusal("record_play", Map.of("play", azulInput("2026-03-20", scoredInput(anna, 40))));

            assertThat(refusal.get("status").asInt()).isEqualTo(422);
            assertThat(refusal.get("code").asString()).isEqualTo("plays.invalidEntry");
            assertThat(refusal.get("reason").asString()).isEqualTo("generic.invalid.tooFewPlayers");
            assertThat(refusal.get("reasonText").asString())
                    .isEqualTo("Add more players. A competitive play needs at least two.");
        }
    }

    @Test
    void aPlayIsHeldToTheApisRules() {
        Map<String, Object> tooLong = new HashMap<>(azulInput("2026-03-20", scoredInput(anna, 40), scoredInput(dora, 55)));
        tooLong.put("location", "x".repeat(Plays.MAX_LOCATION_LENGTH + 1));
        Map<String, Object> nobody = new HashMap<>(azulInput("2026-03-20"));

        try (TestAgent agent = memberAgent()) {
            JsonNode refusal = agent.refusal("record_play", Map.of("play", tooLong));
            assertThat(refusal.get("status").asInt()).isEqualTo(400);
            assertThat(refusal.get("code").asString()).isEqualTo("request.invalid");
            assertThat(refusal.get("errors").get(0).get("field").asString()).isEqualTo("location");
            assertThat(refusal.get("errors").get(0).get("code").asString()).isEqualTo("size");

            JsonNode empty = agent.refusal("record_play", Map.of("play", nobody));
            assertThat(empty.get("errors").get(0).get("field").asString()).isEqualTo("players");
            assertThat(empty.get("errors").get(0).get("code").asString()).isEqualTo("notempty");
        }
    }

    @Test
    void aPlayIsChangedRecalculatedAndDeleted() {
        try (TestAgent agent = TestAgent.connect(port, accounts.apiKey("recorder"))) {
            JsonNode changed = agent.answer(
                    "change_play",
                    Map.of("playId", azulPlay, "play", azulInput("2026-03-15", scoredInput(anna, 40), scoredInput(dora, 35))));
            assertThat(changed.get("play").get("results").get(0).get("placing").asInt()).isEqualTo(1);

            JsonNode recalculated = agent.answer("recalculate_play", Map.of("playId", azulPlay));
            assertThat(recalculated.get("changed").asBoolean()).isFalse();
            assertThat(recalculated.get("play").get("id").asString()).isEqualTo(azulPlay);

            JsonNode deleted = agent.answer("delete_play", Map.of("playId", azulPlay));
            assertThat(deleted.get("deletedPlayId").asString()).isEqualTo(azulPlay);
            assertThat(agent.refusal("show_play", Map.of("playId", azulPlay)).get("code").asString())
                    .isEqualTo("plays.notFound");
        }
    }

    @Test
    void aMemberCannotChangeOrDeleteAnotherAccountsPlay() {
        try (TestAgent agent = memberAgent()) {
            JsonNode changing = agent.refusal(
                    "change_play",
                    Map.of("playId", azulPlay, "play", azulInput("2026-03-15", scoredInput(anna, 40), scoredInput(dora, 35))));
            assertThat(changing.get("status").asInt()).isEqualTo(403);
            assertThat(changing.get("code").asString()).isEqualTo("access.denied");

            assertThat(agent.refusal("delete_play", Map.of("playId", azulPlay)).get("status").asInt())
                    .isEqualTo(403);
        }
    }

    @Test
    void anAgentGivesNoIdForAPlayAndLeavesOutWhatIsOptional() {
        try (TestAgent agent = memberAgent()) {
            JsonNode schema = JSON.valueToTree(agent.tool("record_play").inputSchema());
            JsonNode play = resolved(schema, schema.get("properties").get("play"));

            assertThat(names(play.get("properties")))
                    .doesNotContain("id")
                    .contains("gameId", "playedOn", "location", "players");
            assertThat(ids(play.get("required")))
                    .containsExactlyInAnyOrder("gameId", "playedOn", "recordingMode", "players");
            assertThat(agent.tool("record_play").annotations().destructiveHint()).isFalse();
            assertThat(agent.tool("delete_play").annotations().destructiveHint()).isTrue();
            assertThat(agent.tool("preview_play").annotations().readOnlyHint()).isTrue();
        }
    }

    /** The part of a JSON Schema that a {@code "$ref": "#/$defs/..."} points to, or the part itself. */
    private static JsonNode resolved(JsonNode schema, JsonNode part) {
        if (!part.has("$ref")) {
            return part;
        }
        String name = part.get("$ref").asString().substring("#/$defs/".length());
        return schema.get("$defs").get(name);
    }

    private static List<String> names(JsonNode object) {
        List<String> names = new ArrayList<>();
        object.propertyNames().forEach(names::add);
        return names;
    }

    /** A competitive Play of Azul in points, as an agent gives it. */
    private Map<String, Object> azulInput(String playedOn, Map<?, ?>... results) {
        return Map.of("gameId", azul.toString(), "playedOn", playedOn, "recordingMode", "POINTS", "players", List.of(results));
    }

    private Map<String, Object> calicoInput(Map<?, ?>... results) {
        return Map.of("gameId", calico.toString(), "playedOn", "2026-03-20", "recordingMode", "POINTS", "players", List.of(results));
    }

    private static Map<String, Object> scoredInput(UUID player, int total) {
        return Map.of("playerId", player.toString(), "scores", Map.of("total", total));
    }

    /** A Player's row on Calico's Score Pad, the same for everyone, so that it ends in a tie. */
    private static Map<String, Object> calicoPadInput(UUID player, boolean winner) {
        return Map.of(
                "playerId", player.toString(),
                "scores", Map.of("designGoals", 28, "cats", 23, "buttons", 21),
                "winner", winner);
    }

    /** An agent with the API Key of a Member who may use API Keys. */
    private TestAgent memberAgent() {
        accounts.memberWith("member", Permission.USE_API_KEYS);
        return TestAgent.connect(port, accounts.apiKey("member"));
    }

    /** The ids of the Plays in an answer, or the ids themselves in a list of ids. */
    private static List<String> ids(JsonNode items) {
        List<String> ids = new ArrayList<>();
        items.forEach(item -> ids.add(item.isString() ? item.asString() : item.get("id").asString()));
        return ids;
    }
}
