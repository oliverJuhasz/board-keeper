/**
 * The MCP server at {@code /mcp}, through which AI agents use Board Keeper's tools (ADR 0025).
 *
 * <p>The tools themselves live beside the controllers whose actions they offer, in each module's
 * {@code internal} package, as methods marked {@code @McpTool}. This module finds them, describes
 * them to agents, calls them, and turns what they return or refuse into MCP's answers. Nothing
 * depends on it, so a tool never refers to it.
 */
package io.github.oliverjuhasz.boardkeeper.mcp;
