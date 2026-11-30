package io.github.oliverjuhasz.boardkeeper.mcp.internal;

import io.modelcontextprotocol.server.McpStatelessServerFeatures.SyncToolSpecification;
import io.modelcontextprotocol.spec.McpSchema;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.method.tool.utils.McpJsonSchemaGenerator;
import org.springframework.beans.factory.ListableBeanFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.MethodIntrospector;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.util.ClassUtils;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Finds the methods marked {@code @McpTool} and offers each as a tool of the MCP server.
 *
 * <p>Spring AI can do this by itself, but its way of calling a tool gives a refusal back as the
 * exception's message, and an answer as either JSON for programs or text for the model, never
 * both. Board Keeper wants a refused tool to say why in the API's terms, with the Problem's code,
 * and every answer in both forms (ADR 0025). So its own scanner is switched off in
 * {@code application.properties}, and this class does the same work with Spring AI's parts:
 * {@code @McpTool} names and describes a tool, and Spring AI's schema generator describes its
 * parameters. {@link ToolCalls} then calls it.
 */
@Configuration(proxyBeanMethods = false)
class McpTools {

    /** Only Board Keeper's own beans are searched: no library brings tools of its own. */
    private static final String OWN_PACKAGE = "io.github.oliverjuhasz.boardkeeper.";

    private static final TypeReference<Map<String, Object>> JSON_OBJECT = new TypeReference<>() {};

    /**
     * Every tool, ordered by name. The MCP server takes every bean of this type. Asking each bean's
     * type before creating it keeps beans that have no tools from being created early.
     */
    @Bean
    List<SyncToolSpecification> boardKeeperTools(ListableBeanFactory beans, JsonMapper json, ToolCalls calls) {
        List<SyncToolSpecification> tools = new ArrayList<>();
        for (String name : beans.getBeanDefinitionNames()) {
            Class<?> type = beans.getType(name, false);
            if (type == null || !type.getName().startsWith(OWN_PACKAGE)) {
                continue;
            }
            // A bean with a Permission on a method is a subclass that Spring made to check it.
            Class<?> ownClass = ClassUtils.getUserClass(type);
            Map<Method, McpTool> methods = MethodIntrospector.selectMethods(
                    ownClass,
                    (MethodIntrospector.MetadataLookup<McpTool>)
                            method -> AnnotatedElementUtils.findMergedAnnotation(method, McpTool.class));
            if (methods.isEmpty()) {
                continue;
            }
            Object bean = beans.getBean(name);
            methods.forEach((method, annotation) -> {
                McpSchema.Tool tool = describe(method, annotation, json);
                tools.add(SyncToolSpecification.builder()
                        .tool(tool)
                        .callHandler((context, request) -> calls.call(bean, method, request))
                        .build());
            });
        }
        tools.sort(Comparator.comparing(spec -> spec.tool().name()));
        return tools;
    }

    /** What an agent is told about a tool before it calls it. */
    private static McpSchema.Tool describe(Method method, McpTool annotation, JsonMapper json) {
        String name = annotation.name().isBlank() ? method.getName() : annotation.name();
        McpTool.McpAnnotations hints = annotation.annotations();
        String title = annotation.title().isBlank() ? hints.title() : annotation.title();
        Map<String, Object> inputSchema =
                json.readValue(McpJsonSchemaGenerator.generateForMethodInput(method), JSON_OBJECT);
        return McpSchema.Tool.builder(name, inputSchema)
                .title(title.isBlank() ? name : title)
                .description(annotation.description())
                .annotations(McpSchema.ToolAnnotations.builder()
                        .title(title.isBlank() ? null : title)
                        .readOnlyHint(hints.readOnlyHint())
                        .destructiveHint(hints.destructiveHint())
                        .idempotentHint(hints.idempotentHint())
                        .openWorldHint(hints.openWorldHint())
                        .build())
                .build();
    }
}
