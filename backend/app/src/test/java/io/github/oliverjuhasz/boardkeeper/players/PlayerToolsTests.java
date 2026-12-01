package io.github.oliverjuhasz.boardkeeper.players;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.oliverjuhasz.boardkeeper.AgentTest;
import io.github.oliverjuhasz.boardkeeper.TestAgent;
import io.github.oliverjuhasz.boardkeeper.TestDatabase;
import io.github.oliverjuhasz.boardkeeper.access.Permission;
import io.github.oliverjuhasz.boardkeeper.accounts.internal.TestAccounts;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.JsonNode;

/** The MCP tools about the Players (ADR 0025). */
@AgentTest
class PlayerToolsTests {

    @LocalServerPort
    private int port;

    @Autowired
    private TestDatabase database;

    @Autowired
    private TestAccounts accounts;

    @Autowired
    private Players players;

    @BeforeEach
    void startWithAnAdmin() {
        database.empty();
        accounts.admin("anna");
    }

    @Test
    void listsEveryPlayerByName() {
        players.create("Zsófi");
        players.create("Bence");

        try (TestAgent agent = TestAgent.connect(port, accounts.apiKey("anna"))) {
            JsonNode answer = agent.answer("list_players");

            List<String> names = new ArrayList<>();
            answer.get("players").forEach(player -> names.add(player.get("name").asString()));
            assertThat(names).containsExactly("Bence", "Player of anna", "Zsófi");
        }
    }

    @Test
    void aPlayerIsCreatedRenamedAndRemoved() {
        try (TestAgent agent = TestAgent.connect(port, accounts.apiKey("anna"))) {
            JsonNode created = agent.answer("create_player", Map.of("name", "Zsofi"));
            String id = created.get("id").asString();

            JsonNode renamed = agent.answer("rename_player", Map.of("playerId", id, "name", "Zsófi"));
            assertThat(renamed.get("name").asString()).isEqualTo("Zsófi");
            assertThat(players.find(UUID.fromString(id)).orElseThrow().name()).isEqualTo("Zsófi");

            JsonNode removed = agent.answer("remove_player", Map.of("playerId", id));
            assertThat(removed.get("removedPlayerId").asString()).isEqualTo(id);
            assertThat(players.find(UUID.fromString(id))).isEmpty();
        }
    }

    @Test
    void aNameIsHeldToTheApisRules() {
        players.create("Bence");

        try (TestAgent agent = TestAgent.connect(port, accounts.apiKey("anna"))) {
            JsonNode taken = agent.refusal("create_player", Map.of("name", "Bence"));
            assertThat(taken.get("status").asInt()).isEqualTo(409);
            assertThat(taken.get("code").asString()).isEqualTo("players.nameTaken");

            JsonNode blank = agent.refusal("create_player", Map.of("name", " "));
            assertThat(blank.get("status").asInt()).isEqualTo(400);
            assertThat(blank.get("code").asString()).isEqualTo("request.invalid");
            assertThat(blank.get("errors").get(0).get("field").asString()).isEqualTo("name");
            assertThat(blank.get("errors").get(0).get("code").asString()).isEqualTo("notblank");
        }
    }

    @Test
    void anAgentMayDoOnlyWhatItsAccountMay() {
        // A Member may create Players but not remove them.
        accounts.memberWith("bence", Permission.USE_API_KEYS);
        UUID zsofi = players.create("Zsófi").id();

        try (TestAgent agent = TestAgent.connect(port, accounts.apiKey("bence"))) {
            JsonNode refusal = agent.refusal("remove_player", Map.of("playerId", zsofi.toString()));

            assertThat(refusal.get("status").asInt()).isEqualTo(403);
            assertThat(refusal.get("code").asString()).isEqualTo("access.deniedToApiKey");
            assertThat(players.find(zsofi)).isPresent();
        }
    }

    @Test
    void removingIsMarkedAsDestructiveAndCreatingIsNot() {
        try (TestAgent agent = TestAgent.connect(port, accounts.apiKey("anna"))) {
            var create = agent.tool("create_player").annotations();
            assertThat(create.readOnlyHint()).isFalse();
            assertThat(create.destructiveHint()).isFalse();

            assertThat(agent.tool("rename_player").annotations().destructiveHint()).isTrue();
            var remove = agent.tool("remove_player").annotations();
            assertThat(remove.destructiveHint()).isTrue();
            assertThat(remove.idempotentHint()).isTrue();
        }
    }
}
