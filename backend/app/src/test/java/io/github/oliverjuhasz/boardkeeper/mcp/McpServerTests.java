package io.github.oliverjuhasz.boardkeeper.mcp;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.oliverjuhasz.boardkeeper.AgentTest;
import io.github.oliverjuhasz.boardkeeper.TestAgent;
import io.github.oliverjuhasz.boardkeeper.TestBrowser;
import io.github.oliverjuhasz.boardkeeper.TestDatabase;
import io.github.oliverjuhasz.boardkeeper.access.Permission;
import io.github.oliverjuhasz.boardkeeper.accounts.internal.TestAccounts;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import tools.jackson.databind.JsonNode;

/**
 * The MCP server itself (ADR 0025): who an agent acts as, what it is told on connecting, and who
 * may connect. The tools of each module are tested beside that module's API.
 */
@AgentTest
class McpServerTests {

    /** An agent's first message: what the client is and which version of MCP it speaks. */
    private static final String INITIALIZE = """
            {"jsonrpc": "2.0", "id": 1, "method": "initialize", "params": {
              "protocolVersion": "2025-11-25", "capabilities": {},
              "clientInfo": {"name": "test", "version": "1"}}}""";

    @LocalServerPort
    private int port;

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private TestDatabase database;

    @Autowired
    private TestAccounts accounts;

    @BeforeEach
    void startWithAnAdmin() {
        database.empty();
        accounts.admin("anna");
    }

    @Test
    void anAgentActsAsTheAccountOfItsApiKey() {
        try (TestAgent agent = TestAgent.connect(port, accounts.apiKey("anna"))) {
            JsonNode me = agent.answer("who_am_i");

            assertThat(me.get("username").asString()).isEqualTo("anna");
            assertThat(me.get("playerName").asString()).isEqualTo("Player of anna");
            assertThat(me.get("language").asString()).isEqualTo("en");
            // An API Key never does Admin work, even for an Admin (ADR 0017).
            assertThat(names(me.get("permissions")))
                    .contains(Permission.CREATE_PLAYS.name(), Permission.USE_API_KEYS.name())
                    .doesNotContain(Permission.MANAGE_ROLES.name(), Permission.EXPORT.name());
        }
    }

    @Test
    void anAgentIsToldWhatBoardKeeperIsAndWhatEachToolDoes() {
        try (TestAgent agent = TestAgent.connect(port, accounts.apiKey("anna"))) {
            assertThat(agent.server().serverInfo().name()).isEqualTo("Board Keeper");
            // An agent's app may cut long instructions: Claude Code did after 2,048 characters, and later 4,096.
            assertThat(agent.server().instructions())
                    .contains("who_am_i", "\"names\"")
                    .hasSizeLessThanOrEqualTo(2_048);
            assertThat(agent.server().capabilities().tools()).isNotNull();
            assertThat(agent.server().capabilities().resources()).isNull();
            assertThat(agent.server().capabilities().prompts()).isNull();

            var whoAmI = agent.tool("who_am_i");
            assertThat(whoAmI.description()).isNotBlank();
            assertThat(whoAmI.annotations().readOnlyHint()).isTrue();
            assertThat(whoAmI.annotations().destructiveHint()).isFalse();
            assertThat(whoAmI.annotations().openWorldHint()).isFalse();
        }
    }

    @Test
    void withoutAnApiKeyTheServerAsksForOne() {
        var answer = mvc.post()
                .uri("/mcp")
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON, MediaType.TEXT_EVENT_STREAM)
                .content(INITIALIZE)
                .exchange();

        assertThat(answer).hasStatus(401).bodyJson().isLenientlyEqualTo("{\"code\": \"access.notSignedIn\"}");
        assertThat(answer.getResponse().getHeader(HttpHeaders.WWW_AUTHENTICATE)).isEqualTo("Bearer");
    }

    @Test
    void aSignedInBrowserIsNotEnough() {
        TestBrowser annasBrowser = accounts.signedIn(mvc, "anna");

        var answer = annasBrowser.post("/mcp", INITIALIZE);

        assertThat(answer).hasStatus(401);
        assertThat(answer.getResponse().getHeader(HttpHeaders.WWW_AUTHENTICATE)).isEqualTo("Bearer");
    }

    @Test
    void anApiKeyThatIsNotAcceptedIsRefusedAtOnce() {
        var answer = mvc.post()
                .uri("/mcp")
                .header(HttpHeaders.AUTHORIZATION, "Bearer bk_not-an-api-key")
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON, MediaType.TEXT_EVENT_STREAM)
                .content(INITIALIZE)
                .exchange();

        assertThat(answer).hasStatus(401);
        assertThat(answer.getResponse().getHeader(HttpHeaders.WWW_AUTHENTICATE)).isEqualTo("Bearer");
    }

    @Test
    void anAccountWithoutTheRightToUseApiKeysCannotConnect() {
        accounts.member("bence");
        String bencesApiKey = accounts.apiKey("bence");

        var answer = mvc.post()
                .uri("/mcp")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + bencesApiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON, MediaType.TEXT_EVENT_STREAM)
                .content(INITIALIZE)
                .exchange();

        assertThat(answer).hasStatus(403).bodyJson().isLenientlyEqualTo("{\"code\": \"access.apiKeysNotAllowed\"}");
    }

    @Test
    void theAddressIsNoPageOfTheFrontend() {
        var answer = mvc.get()
                .uri("/mcp")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accounts.apiKey("anna"))
                .exchange();

        // MCP's way of saying that this server opens no stream for messages of its own.
        assertThat(answer).hasStatus(405);
    }

    private static List<String> names(JsonNode array) {
        List<String> names = new ArrayList<>();
        array.forEach(name -> names.add(name.asString()));
        return names;
    }
}
