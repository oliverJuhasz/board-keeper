package io.github.oliverjuhasz.boardkeeper.accounts.internal;

import io.github.oliverjuhasz.boardkeeper.access.CurrentAccount;
import io.github.oliverjuhasz.boardkeeper.accounts.internal.SessionController.AccountResponse;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpTool.McpAnnotations;
import org.springframework.stereotype.Component;

/**
 * The MCP tool beside {@link SessionController}: who an agent acts as (ADR 0025). Like every tool,
 * it is the API's action for an agent, and its description is read by a model, so it is in English
 * only.
 */
@Component
class SessionTools {

    private final SessionResponses responses;

    SessionTools(SessionResponses responses) {
        this.responses = responses;
    }

    @McpTool(
            name = "who_am_i",
            title = "Who am I",
            description = "Who you act as: the Account of your API Key, and its Player, who is \"I\" and \"me\" when"
                    + " the person you help speaks of themselves. Also the language that names come in, and the"
                    + " Permissions the Account holds, which say what you may do.",
            annotations = @McpAnnotations(readOnlyHint = true, destructiveHint = false, openWorldHint = false))
    AccountResponse whoAmI() {
        return responses.of(CurrentAccount.ofThisRequest().orElseThrow()).account();
    }
}
