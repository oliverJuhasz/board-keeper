package io.github.oliverjuhasz.boardkeeper.mcp.internal;

import io.github.oliverjuhasz.boardkeeper.access.CurrentAccount;
import io.github.oliverjuhasz.boardkeeper.games.Games;
import io.github.oliverjuhasz.boardkeeper.language.Language;
import io.github.oliverjuhasz.boardkeeper.problems.Problem;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import jakarta.validation.ConstraintViolationException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.lang.reflect.UndeclaredThrowableException;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.aop.support.AopUtils;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;
import org.springframework.util.ReflectionUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Calls a tool for an agent, and turns what it returns or refuses into MCP's answer.
 *
 * <ul>
 *   <li>An answer goes out twice: as JSON for the agent's program ({@code structuredContent})
 *       and as the same JSON in text, for agents that read only text.
 *   <li>A refusal is an answer marked as an error, so that the model reads it and can put things
 *       right. It has the same {@code status} and {@code code} as the API's answer would, and for
 *       a Game Module's reason, such as {@code generic.invalid.winnerMissing}, the module's text in
 *       the Account's language. The frontend's texts for the codes are not in the backend, and an
 *       agent understands a code such as {@code players.notFound} well enough.
 * </ul>
 */
@Component
class ToolCalls {

    private static final Logger log = LoggerFactory.getLogger(ToolCalls.class);

    private static final TypeReference<Map<String, Object>> JSON_OBJECT = new TypeReference<>() {};

    /** The code the API answers a malformed request with (see {@code ProblemHandler}). */
    private static final String INVALID_REQUEST = "request.invalid";

    private final JsonMapper json;
    private final Games games;

    ToolCalls(JsonMapper json, Games games) {
        this.json = json;
        this.games = games;
    }

    CallToolResult call(Object bean, Method method, CallToolRequest request) {
        Object[] arguments;
        try {
            arguments = argumentsFor(method, request.arguments() == null ? Map.of() : request.arguments());
        } catch (JacksonException e) {
            return refused(HttpStatus.BAD_REQUEST, INVALID_REQUEST, Map.of("detail", e.getOriginalMessage()));
        }
        try {
            return answered(invoke(bean, method, arguments));
        } catch (Problem problem) {
            Map<String, Object> more = new LinkedHashMap<>();
            if (problem.reason() != null) {
                more.put("reason", problem.reason());
                games.text(problem.reason(), language()).ifPresent(text -> more.put("reasonText", text));
            }
            return refused(problem.status(), problem.code(), more);
        } catch (ConstraintViolationException e) {
            return refused(HttpStatus.BAD_REQUEST, INVALID_REQUEST, Map.of("errors", fieldProblems(e)));
        } catch (AccessDeniedException e) {
            // The MCP server takes only API Keys, and the API answers an API Key that may not do
            // something with this code.
            return refused(HttpStatus.FORBIDDEN, "access.deniedToApiKey", Map.of());
        } catch (RuntimeException e) {
            log.error("The tool {} failed", method.getName(), e);
            return refused(HttpStatus.INTERNAL_SERVER_ERROR, "unknown", Map.of());
        }
    }

    /**
     * Which fields broke which rule, as the API reports a request body that breaks one (see
     * {@code ProblemHandler}): {@code [{"field": "players[0].playerId", "code": "notnull"}]}. A
     * controller's {@code @Validated} raised them for the tool's call. Each path starts with the
     * method and its parameter, which the agent never named, so those are left off.
     */
    private static List<Map<String, String>> fieldProblems(ConstraintViolationException e) {
        return e.getConstraintViolations().stream()
                .map(violation -> {
                    String path = violation.getPropertyPath().toString();
                    String field = path.substring(Math.min(path.length(), nthDot(path, 2) + 1));
                    String code = violation.getConstraintDescriptor()
                            .getAnnotation()
                            .annotationType()
                            .getSimpleName()
                            .toLowerCase(Locale.ROOT);
                    return Map.of("field", field, "code", code);
                })
                .sorted(Comparator.comparing(problem -> problem.get("field")))
                .toList();
    }

    /** Where the nth dot in the path is, or the end of the path if it has fewer. */
    private static int nthDot(String path, int n) {
        int at = -1;
        for (int i = 0; i < n; i++) {
            at = path.indexOf('.', at + 1);
            if (at < 0) {
                return path.length();
            }
        }
        return at;
    }

    /** The tool's arguments, converted to its parameters' types the way a request body is. */
    private Object[] argumentsFor(Method method, Map<String, Object> given) {
        Parameter[] parameters = method.getParameters();
        Object[] arguments = new Object[parameters.length];
        for (int i = 0; i < parameters.length; i++) {
            Object value = given.get(parameters[i].getName());
            arguments[i] = value == null
                    ? null
                    : json.convertValue(value, json.getTypeFactory().constructType(parameters[i].getParameterizedType()));
        }
        return arguments;
    }

    /**
     * Calls the method on the bean as Spring made it, so that what Spring adds around it, such as
     * the check of a Permission, takes part.
     */
    private static Object invoke(Object bean, Method method, Object[] arguments) {
        Method invocable = AopUtils.selectInvocableMethod(method, bean.getClass());
        ReflectionUtils.makeAccessible(invocable);
        try {
            return invocable.invoke(bean, arguments);
        } catch (InvocationTargetException e) {
            if (e.getCause() instanceof RuntimeException thrown) {
                throw thrown;
            }
            throw new UndeclaredThrowableException(e.getCause());
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    private CallToolResult answered(Object answer) {
        String text = json.writeValueAsString(answer);
        CallToolResult.Builder result = CallToolResult.builder().addTextContent(text);
        // MCP's structured answer must be a JSON object; every tool returns a record.
        JsonNode tree = json.readTree(text);
        if (tree.isObject()) {
            result.structuredContent(json.convertValue(tree, JSON_OBJECT));
        }
        return result.build();
    }

    private CallToolResult refused(HttpStatus status, String code, Map<String, Object> more) {
        Map<String, Object> problem = new LinkedHashMap<>();
        problem.put("status", status.value());
        problem.put("code", code);
        problem.putAll(more);
        return CallToolResult.builder()
                .isError(true)
                .addTextContent(json.writeValueAsString(problem))
                .build();
    }

    private static Language language() {
        return CurrentAccount.ofThisRequest().map(CurrentAccount::language).orElse(Language.FALLBACK);
    }
}
