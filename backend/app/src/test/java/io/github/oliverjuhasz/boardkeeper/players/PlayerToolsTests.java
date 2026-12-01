package io.github.oliverjuhasz.boardkeeper.players;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.oliverjuhasz.boardkeeper.AgentTest;
import io.github.oliverjuhasz.boardkeeper.TestAgent;
import io.github.oliverjuhasz.boardkeeper.TestDatabase;
import io.github.oliverjuhasz.boardkeeper.accounts.internal.TestAccounts;
import java.util.ArrayList;
import java.util.List;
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
}
