package io.github.oliverjuhasz.boardkeeper.access;

import io.github.oliverjuhasz.boardkeeper.language.Language;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * The signed-in Account behind the current request, with the Permissions it holds right now.
 * It is read from the database on every request, so a change to an Account's Roles takes
 * effect at once.
 *
 * <p>A controller receives it by declaring a parameter
 * {@code @AuthenticationPrincipal CurrentAccount account}. Anything else, such as an MCP tool,
 * asks {@link #ofThisRequest()}.
 *
 * @param language the language of the Account's interface, which MCP tools answer in as well
 */
public record CurrentAccount(
        UUID accountId, UUID playerId, String username, Language language, Set<Permission> permissions) {

    public boolean has(Permission permission) {
        return permissions.contains(permission);
    }

    /**
     * The Account the current request acts as. Spring Security keeps it for the thread that
     * handles the request, which is where an MCP tool runs too. Empty when nobody is signed in.
     */
    public static Optional<CurrentAccount> ofThisRequest() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null && authentication.getPrincipal() instanceof CurrentAccount account
                ? Optional.of(account)
                : Optional.empty();
    }
}
