package io.github.oliverjuhasz.boardkeeper;

import static org.assertj.core.api.Assertions.assertThat;

import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.spec.McpSchema;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import io.modelcontextprotocol.spec.McpSchema.TextContent;
import java.net.http.HttpRequest;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * An AI agent for tests: the MCP Java SDK's own client, which talks to the MCP server of a test
 * application on its port with an API Key, as an agent's app does (ADR 0025).
 */
public final class TestAgent implements AutoCloseable {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final McpSyncClient client;
    private final McpSchema.InitializeResult server;

    private TestAgent(McpSyncClient client) {
        this.client = client;
        this.server = client.initialize();
    }

    /** Connects to the MCP server of the application on this port, with this API Key. */
    public static TestAgent connect(int port, String apiKey) {
        var transport = HttpClientStreamableHttpTransport.builder("http://localhost:" + port)
                .endpoint("/mcp")
                .requestBuilder(HttpRequest.newBuilder().header("Authorization", "Bearer " + apiKey))
                .build();
        return new TestAgent(
                McpClient.sync(transport).requestTimeout(Duration.ofSeconds(10)).build());
    }

    /** What the server told about itself when the agent connected. */
    public McpSchema.InitializeResult server() {
        return server;
    }

    public List<McpSchema.Tool> tools() {
        return client.listTools().tools();
    }

    public McpSchema.Tool tool(String name) {
        return tools().stream()
                .filter(tool -> tool.name().equals(name))
                .findFirst()
                .orElseThrow(() -> new AssertionError("No tool " + name));
    }

    public CallToolResult call(String tool, Map<String, Object> arguments) {
        return client.callTool(new CallToolRequest(tool, arguments));
    }

    /** The answer of a call that must succeed, read from its text. */
    public JsonNode answer(String tool, Map<String, Object> arguments) {
        CallToolResult result = call(tool, arguments);
        assertThat(result.isError()).as("%s refused: %s", tool, textOf(result)).isNotEqualTo(Boolean.TRUE);
        JsonNode answer = JSON.readTree(textOf(result));
        JsonNode structured = JSON.valueToTree(result.structuredContent());
        assertThat(structured).as("the structured answer is the same as the text").isEqualTo(answer);
        return answer;
    }

    public JsonNode answer(String tool) {
        return answer(tool, Map.of());
    }

    /** Why a call that must be refused was, read from its text: its status and code. */
    public JsonNode refusal(String tool, Map<String, Object> arguments) {
        CallToolResult result = call(tool, arguments);
        assertThat(result.isError()).as("%s answered: %s", tool, textOf(result)).isTrue();
        return JSON.readTree(textOf(result));
    }

    private static String textOf(CallToolResult result) {
        return ((TextContent) result.content().getFirst()).text();
    }

    @Override
    public void close() {
        client.closeGracefully();
    }
}
