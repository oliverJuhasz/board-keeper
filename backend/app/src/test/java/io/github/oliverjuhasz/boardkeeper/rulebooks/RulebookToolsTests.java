package io.github.oliverjuhasz.boardkeeper.rulebooks;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.oliverjuhasz.boardkeeper.AgentTest;
import io.github.oliverjuhasz.boardkeeper.TestAgent;
import io.github.oliverjuhasz.boardkeeper.TestDatabase;
import io.github.oliverjuhasz.boardkeeper.access.Permission;
import io.github.oliverjuhasz.boardkeeper.accounts.internal.TestAccounts;
import io.github.oliverjuhasz.boardkeeper.games.Games;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.JsonNode;

/** The MCP tools with which an agent looks up a rule (ADR 0025), over the made-up Rulebooks of the tests. */
@AgentTest
class RulebookToolsTests {

    @LocalServerPort
    private int port;

    @Autowired
    private TestDatabase database;

    @Autowired
    private TestAccounts accounts;

    @Autowired
    private Games games;

    private TestAgent agent;
    private String calico;

    /** A Member who may use API Keys: reading Rulebooks takes no Permission of its own. */
    @BeforeEach
    void connectAsAMember() {
        database.empty();
        games.addGamesOfModules();
        accounts.memberWith("bence", Permission.USE_API_KEYS);
        agent = TestAgent.connect(port, accounts.apiKey("bence"));
        calico = games.findByName("Calico").orElseThrow().id().toString();
    }

    @AfterEach
    void disconnect() {
        agent.close();
    }

    @Test
    void listsTheRulebooksOfAGameWithTheirContents() {
        JsonNode answer = agent.answer("list_rulebooks", Map.of("gameId", calico));

        JsonNode complete = answer.get("rulebooks").get(0);
        assertThat(complete.get("key").asString()).isEqualTo("complete-rules");
        assertThat(complete.get("title").asString()).isEqualTo("Complete rules");
        assertThat(complete.get("characters").asInt()).isGreaterThan(500);
        assertThat(complete.get("contents").asString()).isEqualTo("""
                calico--complete-rules
                  contents
                  setting-up
                  your-turn
                    sewing
                    leaving-the-table
                  the-end
                    sewing-1""");
        assertThat(answer.get("rulebooks").get(1).get("title").asString()).isEqualTo("First game");
        assertThat(answer.get("names").get(calico).asString()).isEqualTo("Calico");
    }

    @Test
    void withoutAGameItListsWhichGamesHaveRulebooks() {
        JsonNode answer = agent.answer("list_rulebooks", Map.of());

        assertThat(answer.get("rulebooks")).hasSize(2);
        JsonNode complete = answer.get("rulebooks").get(0);
        assertThat(complete.get("gameId").asString()).isEqualTo(calico);
        assertThat(complete.get("title").asString()).isEqualTo("Complete rules");
        assertThat(complete.has("contents")).isFalse();
        assertThat(answer.get("names").get(calico).asString()).isEqualTo("Calico");
    }

    @Test
    void aGameWithoutRulebooksHasAnEmptyList() {
        String harmonies = games.findByName("Harmonies").orElseThrow().id().toString();

        assertThat(agent.answer("list_rulebooks", Map.of("gameId", harmonies)).get("rulebooks"))
                .isEmpty();
    }

    @Test
    void aSearchShowsWhatEveryRulebookSays() {
        JsonNode answer = agent.answer("search_rulebooks", Map.of("gameId", calico, "words", "resign quit"));

        JsonNode complete = answer.get("rulebooks").get(0);
        assertThat(complete.get("title").asString()).isEqualTo("Complete rules");
        JsonNode passage = complete.get("passages").get(0);
        assertThat(passage.get("section").asString()).isEqualTo("leaving-the-table");
        assertThat(passage.get("page").asString()).isEqualTo("2");
        // The exception that the other Rulebook leaves out.
        assertThat(passage.get("text").asString()).contains("nobody can resign in the last round");
        assertThat(answer.get("rulebooks").get(1).get("title").asString()).isEqualTo("First game");
        assertThat(answer.get("names").get(calico).asString()).isEqualTo("Calico");
    }

    @Test
    void readsAWholeRulebookOrOneSection() {
        JsonNode whole = agent.answer("read_rulebook", Map.of("gameId", calico, "rulebook", "complete-rules"));
        assertThat(whole.get("title").asString()).isEqualTo("Complete rules");
        assertThat(whole.get("part").asInt()).isEqualTo(1);
        assertThat(whole.get("parts").asInt()).isEqualTo(1);
        assertThat(whole.has("section")).isFalse();
        assertThat(whole.get("text").asString()).contains("## Setting up", "count double.");

        JsonNode turn = agent.answer(
                "read_rulebook", Map.of("gameId", calico, "rulebook", "complete-rules", "section", "your-turn"));
        assertThat(turn.get("section").asString()).isEqualTo("your-turn");
        assertThat(turn.get("page").asString()).isEqualTo("1");
        assertThat(turn.get("text").asString())
                .startsWith("## Your turn")
                .contains("### Leaving the table")
                .doesNotContain("## The end");
    }

    @Test
    void whatDoesNotExistIsRefusedWithTheApisCode() {
        assertThat(refusal(Map.of("gameId", calico, "rulebook", "solo"))).isEqualTo("404 rulebooks.notFound");
        assertThat(refusal(Map.of("gameId", calico, "rulebook", "first-game", "section", "solo")))
                .isEqualTo("404 rulebooks.sectionNotFound");
        assertThat(refusal(Map.of("gameId", calico, "rulebook", "first-game", "part", 2)))
                .isEqualTo("400 request.invalid");
        assertThat(refusal(Map.of("gameId", calico, "rulebook", "first-game", "part", 0)))
                .isEqualTo("400 request.invalid");
    }

    @Test
    void theToolsOnlyReadAndTheAgentIsToldToUseThem() {
        for (String name : List.of("list_rulebooks", "search_rulebooks", "read_rulebook")) {
            assertThat(agent.tool(name).annotations().readOnlyHint()).as(name).isTrue();
            assertThat(agent.tool(name).annotations().destructiveHint()).as(name).isFalse();
            assertThat(agent.server().instructions()).contains(name);
        }
        assertThat(agent.tool("read_rulebook").inputSchema().get("required"))
                .isEqualTo(List.of("gameId", "rulebook"));
    }

    private String refusal(Map<String, Object> arguments) {
        JsonNode refusal = agent.refusal("read_rulebook", arguments);
        return refusal.get("status").asInt() + " " + refusal.get("code").asString();
    }
}
