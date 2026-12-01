package io.github.oliverjuhasz.boardkeeper.games;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.oliverjuhasz.boardkeeper.AgentTest;
import io.github.oliverjuhasz.boardkeeper.TestAgent;
import io.github.oliverjuhasz.boardkeeper.TestDatabase;
import io.github.oliverjuhasz.boardkeeper.accounts.internal.TestAccounts;
import io.github.oliverjuhasz.boardkeeper.gameapi.RecordingMode;
import io.github.oliverjuhasz.boardkeeper.games.Game.RecordingDefaults;
import io.github.oliverjuhasz.boardkeeper.language.Language;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.JsonNode;

/** The MCP tools about the catalogue of Games and their Score Pads (ADR 0025). */
@AgentTest
class GameToolsTests {

    @LocalServerPort
    private int port;

    @Autowired
    private TestDatabase database;

    @Autowired
    private TestAccounts accounts;

    @Autowired
    private Games games;

    private TestAgent agent;

    @BeforeEach
    void connectAsAnAdmin() {
        database.empty();
        games.addGamesOfModules();
        accounts.admin("anna");
        agent = TestAgent.connect(port, accounts.apiKey("anna"));
    }

    @AfterEach
    void disconnect() {
        agent.close();
    }

    @Test
    void listsEveryGameWithTheNameItIsShownUnder() {
        UUID azul = games.create("Azul", new RecordingDefaults(false, RecordingMode.POINTS, false))
                .id();
        UUID calico = games.findByName("Calico").orElseThrow().id();

        JsonNode answer = agent.answer("list_games");

        assertThat(ids(answer.get("games"))).contains(azul.toString(), calico.toString());
        assertThat(answer.get("names").get(azul.toString()).asString()).isEqualTo("Azul");
        assertThat(answer.get("names").get(calico.toString()).asString()).isEqualTo("Calico");
    }

    @Test
    void describesAScorePadInTheLanguageOfTheAccount() {
        // The Account is read afresh on every request, so the agent already connected gets Hungarian.
        accounts.speaks("anna", Language.HUNGARIAN);
        UUID calico = games.findByName("Calico").orElseThrow().id();

        JsonNode answer = agent.answer("describe_score_pad", Map.of("gameId", calico.toString()));

        assertThat(answer.get("game").get("id").asString()).isEqualTo(calico.toString());
        assertThat(answer.get("gameModule").get("key").asString()).isEqualTo("calico");
        assertThat(keys(answer.get("gameModule").get("scorePad").get("categories")))
                .containsExactly("designGoals", "cats", "buttons");
        assertThat(answer.get("names").get("calico.category.cats").asString()).isEqualTo("Macskák");
        assertThat(answer.get("names").get(calico.toString()).asString()).isEqualTo("Calico");
    }

    @Test
    void aGameThatDoesNotExistIsRefusedWithTheApisCode() {
        JsonNode refusal = agent.refusal("describe_score_pad", Map.of("gameId", UUID.randomUUID().toString()));

        assertThat(refusal.get("status").asInt()).isEqualTo(404);
        assertThat(refusal.get("code").asString()).isEqualTo("games.notFound");
    }

    private static List<String> ids(JsonNode array) {
        List<String> ids = new ArrayList<>();
        array.forEach(item -> ids.add(item.get("id").asString()));
        return ids;
    }

    private static List<String> keys(JsonNode array) {
        List<String> keys = new ArrayList<>();
        array.forEach(item -> keys.add(item.get("key").asString()));
        return keys;
    }
}
